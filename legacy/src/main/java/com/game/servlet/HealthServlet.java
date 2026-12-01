package com.game.servlet;

import com.game.util.DBUtil;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 健康检查接口：供部署后自检与脚本轮询使用
 *
 * <p>返回纯文本：</p>
 * <pre>UP db=up time=2026-12-01 15:20:31</pre>
 * <p>数据库不可用时返回 DOWN 并把响应码置为 503，便于脚本直接判断。</p>
 */
@WebServlet("/health")
public class HealthServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        resp.setContentType("text/plain;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");

        String dbState;
        boolean ok;
        try (Connection conn = DBUtil.getConnection()) {
            // 2 秒内能完成一次有效校验即认为数据库可用
            ok = conn.isValid(2);
            dbState = ok ? "up" : "down";
        } catch (Exception e) {
            ok = false;
            dbState = "down";
        }

        String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        resp.setStatus(ok ? HttpServletResponse.SC_OK : HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        PrintWriter out = resp.getWriter();
        out.print((ok ? "UP" : "DOWN") + " db=" + dbState + " time=" + time);
        out.flush();
    }
}
