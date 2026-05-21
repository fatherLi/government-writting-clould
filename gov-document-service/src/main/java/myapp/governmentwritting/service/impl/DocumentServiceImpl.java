package myapp.governmentwritting.service.impl;

import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import myapp.governmentwritting.entity.Document;
import myapp.governmentwritting.mapper.DocumentMapper;
import myapp.governmentwritting.service.DocumentService;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * @description: Document服务实现类，经过微服务/解耦/Kafka日志重构优化
 * @author: Leung Chiu Wai
 * @date: 2026-05-21 09:07:07
 * @version: 2.0
 */
@Slf4j
@Service
public class DocumentServiceImpl implements DocumentService {

    private final DocumentMapper documentMapper;
    private final org.springframework.data.redis.core.RedisTemplate<String, Object> redisTemplate;
    private final RedissonClient redissonClient;

    // 注入标准的 KafkaTemplate 代替原来的数据库 Mapper 和本地线程池
    private final KafkaTemplate<String, String> kafkaTemplate;

    public DocumentServiceImpl(DocumentMapper documentMapper,
                               org.springframework.data.redis.core.RedisTemplate<String, Object> redisTemplate,
                               RedissonClient redissonClient,
                               KafkaTemplate<String, String> kafkaTemplate) {
        this.documentMapper = documentMapper;
        this.redisTemplate = redisTemplate;
        this.redissonClient = redissonClient;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public List<Document> getMyDocuments(Long userId) {
        if (userId == null) {
            log.warn("查询公文列表失败：用户ID为空");
            return Collections.emptyList();
        }
        try {
            log.info("查询用户(ID:{})的全部公文列表", userId);
            LambdaQueryWrapper<Document> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(Document::getUserId, userId);
            queryWrapper.orderByDesc(Document::getCreateTime);
            return documentMapper.selectList(queryWrapper);
        } catch (Exception e) {
            log.error("查询用户公文列表发生数据库异常", e);
            throw new RuntimeException("查询公文列表失败", e);
        }
    }

    @Override
    public List<Document> getRecentDocuments(Long userId) {
        if (userId == null) {
            log.warn("查询最近公文失败：用户ID为空");
            return Collections.emptyList();
        }
        try {
            String key = "recent_docs_zset:" + userId;
            org.redisson.api.RScoredSortedSet<Long> recentDocs = redissonClient.getScoredSortedSet(key);

            // 获取分数最高（最新）的前 10 个 ID
            java.util.Collection<Long> documentIds = recentDocs.valueRangeReversed(0, 9);
            if (documentIds == null || documentIds.isEmpty()) {
                return Collections.emptyList();
            }

            // 批量查库获取详细信息
            List<Document> docs = documentMapper.selectBatchIds(documentIds);

            // 按照 ZSet 中最新的顺序重新排序返回
            return documentIds.stream()
                    .map(id -> docs.stream().filter(d -> d.getId().equals(id)).findFirst().orElse(null))
                    .filter(d -> d != null)
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("查询用户(ID:{})最近访问公文列表异常", userId, e);
            return Collections.emptyList();
        }
    }

    @Override
    public void addRecentDocument(Long userId, Long documentId) {
        if (userId == null || documentId == null) {
            log.warn("添加最近浏览记录失败：参数缺失");
            return;
        }

        try {
            String key = "recent_docs_zset:" + userId;
            long currentTime = System.currentTimeMillis();

            // 1. 同步刷新本地缓存和权重
            redisTemplate.opsForZSet().add(key, documentId.toString(), currentTime);
            org.redisson.api.RScoredSortedSet<Long> recentDocs = redissonClient.getScoredSortedSet(key);
            recentDocs.add(currentTime, documentId);
            recentDocs.removeRangeByRank(0, -51); // 截断保留前 50 条

            // 2. 🌟 核心微服务改造：组装 JSON 对象，通过 Kafka 把日志发出，实现彻底的物理异步解耦！
            JSONObject logMsg = new JSONObject();
            logMsg.put("userId", userId);
            logMsg.put("documentId", documentId);
            logMsg.put("accessTime", currentTime);

            // 发送给 Kafka 专属的日志管道，由系统模块消费者专门落盘
            kafkaTemplate.send("doc-access-log-topic", logMsg.toJSONString());
            log.info("已将浏览日志抛入 Kafka 管道：{}", logMsg.toJSONString());

        } catch (Exception e) {
            log.error("添加最近浏览缓存记录(用户ID:{}, 文档ID:{})发生异常", userId, documentId, e);
        }
    }

    @Override
    public Document getDocumentById(Long documentId, Long userId) {
        if (documentId == null || userId == null) {
            log.warn("获取公文详情失败：参数缺失");
            return null;
        }
        try {
            Document document = documentMapper.selectById(documentId);
            if (document != null && document.getUserId().equals(userId)) {
                addRecentDocument(userId, documentId);
                return document;
            } else {
                log.warn("未找到该公文或该用户(ID:{})无权访问公文(ID:{})", userId, documentId);
                return null;
            }
        } catch (Exception e) {
            log.error("获取公文详情(文档ID:{})异常", documentId, e);
            throw new RuntimeException("获取公文详情失败", e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Document createDocument(Document document, Long userId) {
        document.setUserId(userId);
        document.setCreateTime(LocalDateTime.now());
        document.setUpdateTime(LocalDateTime.now());
        documentMapper.insert(document);
        addRecentDocument(userId, document.getId());
        return document;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDocument(Document document, Long userId) {
        document.setUpdateTime(LocalDateTime.now());
        LambdaQueryWrapper<Document> updateWrapper = new LambdaQueryWrapper<>();
        updateWrapper.eq(Document::getId, document.getId())
                .eq(Document::getUserId, userId);

        int rows = documentMapper.update(document, updateWrapper);
        if (rows > 0) {
            addRecentDocument(userId, document.getId());
            return true;
        }
        return false;
    }
}