package com.hmdp.utils;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.hmdp.entity.Shop;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.cache.CacheProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import static com.hmdp.utils.RedisConstants.CACHE_SHOP_KEY;
import static com.hmdp.utils.RedisConstants.LOCK_SHOP_KEY;

@Slf4j
@Component
public class CacheClient {
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    public void set(String key, Object value) {
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(value));
    }
    public void setWithExpire(String key, Object value, Long time, TimeUnit unit) {
        RedisData redisData = new RedisData();
        redisData.setData(value);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(unit.toSeconds(time)));
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(redisData));
    }

    //使用Class<R>保证是class类型的对象
    //使用空值防止缓存穿透
    public <R,ID> R queryWithPassThrough(String keyPrefix, ID id, Class<R> type, Long time, TimeUnit unit, Function<ID,R> dbFallback) {
        String key = keyPrefix + id;
        String json=  stringRedisTemplate.opsForValue().get(key);
        if(StrUtil.isNotBlank( json)){
            return JSONUtil.toBean(json, type);
        }
        //处理存空值的情况
        if(json!=null){
            return null;
        }
        //在数据库中查找
        R r= dbFallback.apply(id);
        if(r==null){
            stringRedisTemplate.opsForValue().set(key,"",time,unit);
            return null;
        }
        this.set(key,r);
        return r;
    }
    private static  final ExecutorService CACHE_REBUILD_EXECUTOR = Executors.newFixedThreadPool(10);

    //使用逻辑过期防止缓存击穿
    public <R,ID> R queryWithLogicExpire(String keyPrefix, ID id, Class <R>type,Function<ID,R> dbFallback,Long time, TimeUnit unit) {
            String key= keyPrefix + id;
            String json=  stringRedisTemplate.opsForValue().get(key);
            //存了空值直接返回
            if(StrUtil.isBlank(json)){
                return null;
            }
            RedisData redisData = JSONUtil.toBean(json, RedisData.class);
            LocalDateTime expireTime = redisData.getExpireTime();
            R r= JSONUtil.toBean((JSONObject) redisData.getData(), type);
            if(expireTime.isAfter(LocalDateTime.now())){
                return r;
            }
            Boolean lock=tryLock(LOCK_SHOP_KEY+id);
            if(lock){
                CACHE_REBUILD_EXECUTOR.submit(() -> {
                    try {
                        R r1= dbFallback.apply(id);
                        //开启新线程，防止缓存击穿
                        this.setWithExpire(key,r1,time,unit);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                    finally {
                        unLock(LOCK_SHOP_KEY+id);
                    }
                });
            }
            return r;
        }
    private boolean tryLock(String key){
        Boolean flag= stringRedisTemplate.opsForValue().setIfAbsent(key,"1",10,TimeUnit.SECONDS);
        return BooleanUtil.isTrue(flag);
    }
    private void unLock(String key) {
        Boolean flag = stringRedisTemplate.delete(key);
    }
    }


