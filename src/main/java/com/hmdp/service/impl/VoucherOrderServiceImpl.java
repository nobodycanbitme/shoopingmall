package com.hmdp.service.impl;

import com.hmdp.dto.Result;
import com.hmdp.entity.SeckillVoucher;
import com.hmdp.entity.Voucher;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.mapper.VoucherOrderMapper;
import com.hmdp.service.ISeckillVoucherService;
import com.hmdp.service.IVoucherOrderService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.service.IVoucherService;
import com.hmdp.utils.RedisIdWorker;
import com.hmdp.utils.SimpleRedisLock;
import com.hmdp.utils.UserHolder;
import org.springframework.aop.framework.AopContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class VoucherOrderServiceImpl extends ServiceImpl<VoucherOrderMapper, VoucherOrder> implements IVoucherOrderService {
   @Resource
   private StringRedisTemplate stringRedisTemplate;
    @Autowired
    ISeckillVoucherService seckillVoucherService;
    @Resource
    RedisIdWorker redisIdWorker;
    @Override

    public Result seckillVoucher(Long voucherId) {
      SeckillVoucher voucher = seckillVoucherService.getById(voucherId);
      if(voucher.getBeginTime().isAfter(LocalDateTime.now())){
          return Result.fail("秒杀尚未开始");
      }
      if(voucher.getEndTime().isBefore(LocalDateTime.now())){
          return Result.fail("秒杀已经结束");
      }
      if(voucher.getStock()<1){
          return Result.fail("库存不足");
      }
        //一人一单
//        Long userId= UserHolder.getUser().getId();
//            synchronized (userId.toString().intern()){
//                IVoucherOrderService proxy=(IVoucherOrderService) AopContext.currentProxy();
//                return  proxy.createVoucherOrder(voucherId);
//            }
        //创建锁对象
        Long userId= UserHolder.getUser().getId();
        SimpleRedisLock lock = new SimpleRedisLock("order"+userId, stringRedisTemplate);
        boolean isLock = lock.tryLock(120000L);
        if(!isLock){
            //获取锁失败
            return Result.fail("不允许重复下单");
        }
        try {
            return createVoucherOrder(voucherId);
        }
        finally {
            lock.unLock();
        }
    }
    @Transactional
   public Result createVoucherOrder(Long voucherId){
        Long UserId = UserHolder.getUser().getId();
        int count = query().eq("user_id", UserId)
                .eq("voucher_id", voucherId)
                .count();
        if(count>0){
            return Result.fail("一人一单");
        }
        boolean success =  seckillVoucherService.update().setSql("stock=stock-1")
                .eq("voucher_id",voucherId)
                .gt("stock",0)
                .update();
        if(!success){
            return ResponseEntity
                    .status(409)
                    .body(Result.fail("库存不足")).getBody();
        }

        //创建订单
        VoucherOrder order = new VoucherOrder();
        long orderId =  redisIdWorker.nextId("order");
        order.setId(orderId);
        Long userId= UserHolder.getUser().getId();
        order.setUserId(userId);
        order.setVoucherId(voucherId);
        save(order);
        return Result.ok(orderId);
    }
}
