package com.game.servlet;

import com.game.entity.Orders;
import com.game.entity.User;
import com.game.service.OrderService;
import com.game.service.ReviewService;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 评价控制器：GET 显示评价页，POST 提交评价
 *
 * <p>GET 与 POST 都做归属校验：原实现 GET 只按 orderId 取订单，
 * 任何人改一下地址栏就能看到别人订单的金额、陪玩师与备注（水平越权）。
 * 现在非本人且非管理员一律拒绝，与 POST 的校验口径保持一致。</p>
 */
@WebServlet("/review/add")
public class ReviewServlet extends HttpServlet {

    private ReviewService reviewService = new ReviewService();
    private OrderService orderService = new OrderService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User loginUser = (User) req.getSession().getAttribute("loginUser");
        int orderId;
        try {
            orderId = Integer.parseInt(req.getParameter("orderId"));
        } catch (Exception e) {
            reject(req, resp, "订单参数错误");
            return;
        }
        try {
            Orders order = orderService.findById(orderId);
            if (order == null) {
                reject(req, resp, "订单不存在");
                return;
            }
            if (!order.getUserId().equals(loginUser.getId()) && loginUser.getRole() != 2) {
                reject(req, resp, "无权查看他人订单");
                return;
            }
            if (order.getStatus() != 3) {
                reject(req, resp, "当前订单状态不可评价");
                return;
            }
            req.setAttribute("order", order);
        } catch (Exception e) {
            reject(req, resp, "查询订单失败：" + e.getMessage());
            return;
        }
        req.getRequestDispatcher("/review.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        User loginUser = (User) req.getSession().getAttribute("loginUser");
        int orderId;
        int score;
        try {
            orderId = Integer.parseInt(req.getParameter("orderId"));
            score = Integer.parseInt(req.getParameter("score"));
        } catch (NumberFormatException e) {
            req.setAttribute("msg", "参数格式错误");
            req.getRequestDispatcher("/review.jsp").forward(req, resp);
            return;
        }
        String content = req.getParameter("content");
        try {
            // 评价成功：评价 + 订单完成 + 评分刷新 + 结算，同一事务
            reviewService.submit(loginUser, orderId, score, content);
            resp.sendRedirect(req.getContextPath() + "/order/list");
        } catch (Exception e) {
            req.setAttribute("msg", e.getMessage());
            try {
                req.setAttribute("order", orderService.findById(orderId));
            } catch (Exception ignored) { }
            req.getRequestDispatcher("/review.jsp").forward(req, resp);
        }
    }

    /** 统一拒绝：回到订单列表并提示，不回显被拒绝订单的任何字段 */
    private void reject(HttpServletRequest req, HttpServletResponse resp, String msg)
            throws ServletException, IOException {
        req.setAttribute("msg", msg);
        User loginUser = (User) req.getSession().getAttribute("loginUser");
        try {
            req.setAttribute("orderList", new OrderService().listForUser(loginUser, null));
        } catch (Exception ignored) { }
        req.getRequestDispatcher("/order_list.jsp").forward(req, resp);
    }
}
