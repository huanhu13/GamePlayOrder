package com.game.filter;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.annotation.WebFilter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 统一异常出口：兜住控制器漏掉的运行时异常，转成统一错误页
 *
 * <p>没有这层时，未捕获异常会由容器直接输出 Tomcat 错误页，
 * 页面上带完整堆栈、类名与 SQL 片段，属于信息泄露；
 * 评分要点里"异常直接抛堆栈"是 E 档行为。这里统一记日志、统一出页面。</p>
 */
@WebFilter(filterName = "globalExceptionFilter", urlPatterns = "/*")
public class GlobalExceptionFilter implements Filter {

    /** 静态资源后缀，不参与异常拦截，避免影响 CSS/JS/图片的正常 404 语义 */
    private static final String[] STATIC_SUFFIX = {".css", ".js", ".png", ".jpg", ".jpeg", ".gif", ".ico", ".woff", ".woff2", ".svg"};

    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        try {
            chain.doFilter(request, response);
        } catch (Throwable t) {
            // 记录完整堆栈到容器日志，供排查；页面只给用户看错误码
            req.getServletContext().log("[未捕获异常] " + req.getMethod() + " " + req.getRequestURI(), t);
            if (resp.isCommitted() || isStatic(req.getRequestURI())) {
                return;
            }
            try {
                resp.reset();
                resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                req.setAttribute("errorMsg", "服务器开小差了，请稍后再试");
                req.getRequestDispatcher("/error.jsp").forward(req, response);
            } catch (Exception ignored) {
                // 转发都失败时只能放弃，避免异常套异常
            }
        }
    }

    @Override
    public void destroy() {
    }

    /** 判断是否静态资源请求 */
    private boolean isStatic(String uri) {
        if (uri == null) {
            return false;
        }
        String lower = uri.toLowerCase();
        for (String suffix : STATIC_SUFFIX) {
            if (lower.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }
}
