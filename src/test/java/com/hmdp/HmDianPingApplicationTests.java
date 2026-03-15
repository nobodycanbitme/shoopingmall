package com.hmdp;

import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisIdWorker;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.info.ProjectInfoProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import javax.annotation.Resource;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SpringBootTest
class HmDianPingApplicationTests {
    @Resource
    RedisIdWorker redisIdWorker;
    //创建500个线程
    private ExecutorService es= Executors.newFixedThreadPool(300);
    @Test
       void TestIdWorker() throws InterruptedException {
       CountDownLatch latch= new CountDownLatch(300);
        Runnable task=()->{
            for(int i=0;i<100;i++){
                long id= redisIdWorker.nextId("order");
                System.out.println("id = " + id);
            }
            latch.countDown();
        };
        long begin=System.currentTimeMillis();
        //在这个500个线程中执行一次task
        for (int i=0;i<300;i++){
            es.submit( task);
        }
        latch.await();
        long end=System.currentTimeMillis();
        System.out.println("耗时："+(end-begin));
    }

}
