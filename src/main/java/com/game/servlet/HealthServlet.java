package com.game.servlet;

import com.game.util.DBUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Connection;

/**
 * 健康检查接口：部署后用于判定"应用 + 数据库"是否真的可用
 *
 * <p>返回 200 + {@code UP db=up} 表示应用已启动且数据源可连通；
 * 数据库不可用时返回 503 + {@code DOWN db=down}。</p>
 */
@WebServlet("/health")
public class HealthServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/plain;charset=UTF-8");
        boolean dbOk = false;
        try {
            Connection conn = DBUtil.getConnection();
            try {
                dbOk = conn.isValid(2);
            } finally {
                conn.close();
            }
        } catch (Throwable ignore) {
            dbOk = false;
        }
        if (!dbOk) {
            resp.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        }
        resp.getWriter().println((dbOk ? "UP db=up" : "DOWN db=down")
                + " time=" + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date()));
    }
}
