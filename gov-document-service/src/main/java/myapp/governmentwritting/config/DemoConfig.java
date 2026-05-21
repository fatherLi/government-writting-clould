//@Component
//@Slf4j
//public class SsoTokenAuthenticationFilter extends OncePerRequestFilter {
//
//    private final RestTemplate restTemplate;
//    private final ExecutorService logExecutor = Executors.newFixedThreadPool(10); // 独立日志线程池
//
//    public SsoTokenAuthenticationFilter(RestTemplateBuilder builder) {
//        // 设置远程调用超时，防止拖垮子系统
//        this.restTemplate = builder
//                .setConnectTimeout(Duration.ofSeconds(2))
//                .setReadTimeout(Duration.ofSeconds(3))
//                .build();
//    }
//
//    @Override
//    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
//            throws ServletException, IOException {
//
//        // 1. 提取 Token (优先从 Header, 其次从 URL 参数)
//        String token = request.getHeader("X-SSO-Token");
//        if (!StringUtils.hasText(token)) {
//            token = request.getParameter("ssoToken");
//        }
//
//        if (StringUtils.hasText(token)) {
//            try {
//                // 2. 远程调用 SSO 校验
//                SsoUserInfo userInfo = verifyWithSso(token);
//
//                if (userInfo != null && userInfo.active()) {
//                    // 3. 构建本地 SecurityContext
//                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
//                            userInfo.username(), null,
//                            userInfo.permissions().stream().map(SimpleGrantedAuthority::new).toList()
//                    );
//                    SecurityContextHolder.getContext().setAuthentication(auth);
//
//                    // 4. 异步记录登录日志 (不阻塞主流程)
//                    asyncLog(userInfo, request);
//
//                    // 5. 如果 Token 在 URL 中，建议在此处重定向清理 URL (可选)
//                }
//            } catch (Exception e) {
//                log.error("SSO Token 校验异常: {}", e.getMessage());
//                // 生产环境建议根据业务决定是否抛出异常
//            }
//        }
//
//        chain.doFilter(request, response);
//    }
//
//    private SsoUserInfo verifyWithSso(String token) {
//        String ssoUrl = "http://sso-server.com/api/introspect";
//        // 这里可以增加简单的本地缓存逻辑 (如 Caffeine)
//        return restTemplate.postForObject(ssoUrl, Map.of("token", token), SsoUserInfo.class);
//    }
//
//    private void asyncLog(SsoUserInfo user, HttpServletRequest request) {
//        String ip = request.getRemoteAddr();
//        logExecutor.execute(() -> {
//            log.info("子系统准入日志: 用户ID={}, IP={}, 准入时间={}",
//                    user.userId(), ip, LocalDateTime.now());
//            // 这里可以写数据库操作：loginLogMapper.insert(...)
//        });
//    }
//}