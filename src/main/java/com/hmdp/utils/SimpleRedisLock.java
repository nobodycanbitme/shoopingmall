package com.hmdp.utils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

public class SimpleRedisLock implements  ILock{
    private StringRedisTemplate  stringRedisTemplate;
    private String name;
    private static final String KEY_PREFIX = "lock:";
    private static final String ID_PREFIX = UUID.randomUUID().toString();
    public SimpleRedisLock(String name, StringRedisTemplate stringRedisTemplate) {
        this.name = name;
        this.stringRedisTemplate = stringRedisTemplate;
    }
    @Override
    public boolean tryLock(Long timeoutSec) {
        //value要使用线程标识  使用uuid+线程id
       String value=ID_PREFIX+Thread.currentThread().getId()+"";
       Boolean success= stringRedisTemplate.opsForValue().setIfAbsent(KEY_PREFIX+name,value,timeoutSec, TimeUnit.MILLISECONDS);
       //防止拆箱时候有空指针
       return Boolean.TRUE.equals(success);
    }

    @Override
    public void unLock() {
        String value=ID_PREFIX+Thread.currentThread().getId()+"";
        String id =stringRedisTemplate.opsForValue().get(KEY_PREFIX+name);
        //判断是否一致 一致就释放锁
        if (value.equals(id)){
            stringRedisTemplate.delete(KEY_PREFIX+name);
        }
       return;
    }
}
