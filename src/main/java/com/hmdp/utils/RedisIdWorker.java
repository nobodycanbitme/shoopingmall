package com.hmdp.utils;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

@Component

public class RedisIdWorker {
    //利用redis生成全局唯一id
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    private static final long START_TIMESTAMP = 1773440310L;
    private static final int COUNT_BITS = 32;
    public long nextId(String keyPrefix){
        //生成时间戳
        LocalDateTime now=LocalDateTime.now();
        long nowSecond=LocalDateTime.now().toEpochSecond(ZoneOffset.UTC);
        long timeStamp=nowSecond-START_TIMESTAMP;
        //生成序列号
        //获取当前日期 精确到天
        String date=now.format(DateTimeFormatter.ofPattern("yyyy:MM:dd"));
        //自增长 把这个时刻对应的key 对应的value+1 从而生成一个自增的序列号
        long count=stringRedisTemplate.opsForValue().increment("icr:"+keyPrefix+":"+date);
        //timeStap左移32位 然后与count做或操作 从而让最低32位都是count
        return timeStamp<<COUNT_BITS | count;
    }
}
