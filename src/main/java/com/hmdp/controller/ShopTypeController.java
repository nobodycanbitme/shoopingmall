package com.hmdp.controller;


import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.dto.Result;
import com.hmdp.entity.ShopType;
import com.hmdp.service.IShopTypeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;


import static com.hmdp.utils.RedisConstants.CACHE_SHOP_TYPE_KEY;

/**
 * <p>
 * 前端控制器
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@RestController
@RequestMapping("/shop-type")
public class ShopTypeController {
    @Resource
    private IShopTypeService typeService;
    @Autowired
    private StringRedisTemplate redisTemplate;
    @GetMapping("list")
    public Result queryTypeList() {
        String key = CACHE_SHOP_TYPE_KEY;
        
        try {
            List<String> list = redisTemplate.opsForList().range(key, 0, -1);
            if (list != null && !list.isEmpty()) {
                List<ShopType> typeList = list.stream()
                        .map(type -> JSONUtil.toBean(type, ShopType.class))
                        .collect(Collectors.toList());
                return Result.ok(typeList);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        List<ShopType> typeList = typeService
                .query().orderByAsc("sort").list();
        
        if (typeList != null && !typeList.isEmpty()) {
            try {
                redisTemplate.delete(key);
                for (ShopType type : typeList) {
                    redisTemplate.opsForList().rightPush(key, JSONUtil.toJsonStr(type));
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        
        return Result.ok(typeList);
    }
}
