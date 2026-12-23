package com.game.servlet;

import com.game.entity.User;
import com.game.service.OrderService;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 订单列表控制器：按登录角色展示订单（普通用户/陪玩师/管理员）
 *
 * <p>支持 {@code ?status=0..5} 状态筛选。非法状态值不报错，退化为"全部"，
 * 避免用户手改地址栏参数把页面打崩。</p>
 */
@WebServlet("/order/list")
public class OrderListServlet extends HttpServlet {

    private OrderService orderService = new OrderService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User loginUser = (User) req.getSession().getAttribute("loginUser");
        if (loginUser == null) {
            resp.sendRedirect(req.getContextPath() + "/login.jsp");
            return;
        }
        Integer status = parseStatus(req.getParameter("status"));
        try {
            req.setAttribute("orderList", orderService.listForUser(loginUser, status));
        } catch (Exception e) {
            req.setAttribute("msg", "查询订单失败：" + e.getMessage());
        }
        req.setAttribute("status", status);
        req.getRequestDispatcher("/order_list.jsp").forward(req, resp);
    }

    /** 解析状态筛选参数，非法值返回 null（查全部） */
    private Integer parseStatus(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            int value = Integer.parseInt(raw.trim());
            return (value >= 0 && value <= 5) ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
