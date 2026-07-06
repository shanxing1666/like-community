package com.likecommunity.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.likecommunity.common.enums.ResultCode;
import com.likecommunity.common.exception.BizException;
import com.likecommunity.entity.OrderInfo;
import com.likecommunity.mapper.OrderInfoMapper;
import org.springframework.stereotype.Service;

/**
 * 订单查询 — 纯读操作，独立出来方便加缓存或切换数据源
 */
@Service
public class OrderQueryService {

    private final OrderInfoMapper orderInfoMapper;

    public OrderQueryService(OrderInfoMapper orderInfoMapper) {
        this.orderInfoMapper = orderInfoMapper;
    }

    public OrderInfo getOrderDetail(Long userId, String orderNo) {
        OrderInfo order = orderInfoMapper.selectOne(
                new LambdaQueryWrapper<OrderInfo>().eq(OrderInfo::getOrderNo, orderNo));
        if (order == null || !order.getUserId().equals(userId)) {
            throw new BizException(ResultCode.ORDER_NOT_EXIST);
        }
        return order;
    }

    public Page<OrderInfo> getUserOrders(Long userId, int page, int size, Integer status) {
        LambdaQueryWrapper<OrderInfo> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OrderInfo::getUserId, userId);
        if (status != null) wrapper.eq(OrderInfo::getStatus, status);
        wrapper.orderByDesc(OrderInfo::getCreateTime);
        return orderInfoMapper.selectPage(new Page<>(page, size), wrapper);
    }

    /** 管理员：查看全部订单 */
    public Page<OrderInfo> listAll(int page, int size) {
        return orderInfoMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<OrderInfo>().orderByDesc(OrderInfo::getCreateTime));
    }
}
