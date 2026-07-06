package com.likecommunity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.likecommunity.entity.ProductSku;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ProductSkuMapper extends BaseMapper<ProductSku> {

    /**
     * 扣减库存 (带乐观锁，防止超卖)
     */
    @Update("UPDATE product_sku SET stock = stock - #{quantity}, locked_stock = locked_stock + #{quantity} " +
            "WHERE id = #{skuId} AND stock >= #{quantity}")
    int deductStock(@Param("skuId") Long skuId, @Param("quantity") int quantity);

    /**
     * 释放锁定库存 (订单取消/超时)
     */
    @Update("UPDATE product_sku SET locked_stock = locked_stock - #{quantity} " +
            "WHERE id = #{skuId} AND locked_stock >= #{quantity}")
    int releaseLockedStock(@Param("skuId") Long skuId, @Param("quantity") int quantity);

    /**
     * 确认扣除锁定库存 (支付成功)
     */
    @Update("UPDATE product_sku SET locked_stock = locked_stock - #{quantity} " +
            "WHERE id = #{skuId} AND locked_stock >= #{quantity}")
    int confirmDeductStock(@Param("skuId") Long skuId, @Param("quantity") int quantity);
}
