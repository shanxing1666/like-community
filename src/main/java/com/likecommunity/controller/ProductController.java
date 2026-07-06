package com.likecommunity.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.likecommunity.common.result.Result;
import com.likecommunity.entity.ProductCategory;
import com.likecommunity.entity.ProductSku;
import com.likecommunity.entity.ProductSpu;
import com.likecommunity.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "商品模块", description = "商品分类/SPU/SKU查询")
@RestController
@RequestMapping("/api/product")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @Operation(summary = "查询分类树")
    @GetMapping("/category/tree")
    public Result<List<ProductCategory>> getCategoryTree() {
        return Result.ok(productService.getCategoryTree());
    }

    @Operation(summary = "分页查询商品列表")
    @GetMapping("/page")
    public Result<Page<ProductSpu>> getProductPage(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") int size,
            @Parameter(description = "分类ID") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "搜索关键词") @RequestParam(required = false) String keyword) {
        return Result.ok(productService.getProductPage(page, size, categoryId, keyword));
    }

    @Operation(summary = "查询商品详情(含SKU)")
    @GetMapping("/detail/{spuId}")
    public Result<ProductSpu> getProductDetail(@PathVariable Long spuId) {
        return Result.ok(productService.getProductDetail(spuId));
    }

    @Operation(summary = "查询SKU详情(含实时库存)")
    @GetMapping("/sku/{skuId}")
    public Result<ProductSku> getSkuDetail(@PathVariable Long skuId) {
        return Result.ok(productService.getSkuDetail(skuId));
    }
}
