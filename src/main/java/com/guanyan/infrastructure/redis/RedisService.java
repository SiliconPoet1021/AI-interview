package com.guanyan.infrastructure.redis;

import com.guanyan.common.exception.BusinessException;
import com.guanyan.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.*;
import org.redisson.api.options.KeysScanOptions;
import org.redisson.api.stream.*;
import org.redisson.client.RedisException;
import org.redisson.client.codec.StringCodec;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

@Slf4j
@Service
@RequiredArgsConstructor
public class RedisService {
    private final RedissonClient redissonClient;
    private final ConcurrentMap<String, StreamMessageId> streamReclaimCursors = new ConcurrentHashMap<>();

    public <T> void set(String key, T value) {
        RBucket<T> bucket = redissonClient.getBucket(key);
        bucket.set(value);
    }

    public <T> void set(String key, T value, Duration ttl){
        RBucket<T> bucket = redissonClient.getBucket(key);
        bucket.set(value, ttl);
    }

    public <T> T getOrLoad(String key, Duration ttl, Function<String, T> loader) {
        RBucket<T> bucket = redissonClient.getBucket(key);
        T value = bucket.get();
        if (value == null){
            value = loader.apply(key);
            if (value != null){
                bucket.set(value,ttl);
            }
        }
        return value;
    }

    public boolean delete(String key) {
        return redissonClient.getBucket(key).delete();
    }

    public boolean exists(String key) {
        return redissonClient.getBucket(key).isExists();
    }

    public boolean expire(String key, Duration ttl) {
        return redissonClient.getBucket(key).expire(ttl);
    }

    public long getTimeToLive(String key) {
        return redissonClient.getBucket(key).remainTimeToLive();
    }

    public <K,V> void hSet(String key,K field,V value){
        RMap<K,V> map = redissonClient.getMap(key);
        map.put(field,value);
    }

    public <K,V> Map<K,V> hGetAll(String key){
        RMap<K,V> map = redissonClient.getMap(key);
        return map.readAllMap();
    }

    public <K,V> boolean hDelete(String key,K field){
        RMap<K,V> map = redissonClient.getMap(key);
        return map.remove(field) != null;
    }

    public <K> boolean hExists(String key,K field){
        RMap<K, Objects> map = redissonClient.getMap(key);
        return map.containsKey(field);
    }

    public RLock getLock(String lockKey) {
        return redissonClient.getLock(lockKey);
    }

    public boolean tryLock(String lockKey, long waitTime, long leaseTime, TimeUnit unit) {
        RLock lock = redissonClient.getLock(lockKey);
        try {
            return lock.tryLock(waitTime,leaseTime,unit);
        }catch (InterruptedException e){
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public void unlock(String lockKey) {
        RLock lock = redissonClient.getLock(lockKey);
        if (lock.isHeldByCurrentThread()) {
            lock.unlock();
        }
    }

    public <T> T executeWithLock(String lockKey,long waitTime,long leaseTime,
                                 TimeUnit unit, LockedOperation<T> operation) {
        RLock lock = redissonClient.getLock(lockKey);
        try {
            if (lock.tryLock(waitTime,leaseTime,unit)){
                try {
                    return operation.execute();
                }finally {
                    lock.unlock();
                }
            }
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"获取锁失败:"+lockKey);
        }catch (InterruptedException e){
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.INTERNAL_ERROR,"获取锁被中断:"+lockKey);
        }
    }

    @FunctionalInterface
    public interface LockedOperation<T>{
        T execute();
    }

    @FunctionalInterface
    public interface StreamMessageProcessor{
        void process(StreamMessageId messageId,Map<String,String> data);
    }

    public boolean streamConsumeMessages(
            String streamKey,
            String groupName,
            String consumerName,
            int count,
            long blockTimeoutMs,
            StreamMessageProcessor processor){
        return streamConsumeMessages(
                streamKey,
                groupName,
                consumerName,
                count,
                blockTimeoutMs,
                0L,
                processor
        );
    }

    public boolean streamConsumeMessages(
            String streamKey,
            String groupName,
            String consumerName,
            int count,
            long blockTimeoutMs,
            long pendingIdleTimeoutMs,
            StreamMessageProcessor processor){
     return streamConsumeMessages(
             streamKey,
             groupName,
             consumerName,
             count,blockTimeoutMs,
             pendingIdleTimeoutMs,
             processor
     );
    }

    public boolean streamConsumeMessages(
            String streamKey,
            String groupName,
            String consumerName,
            int count,
            long blockTimeoutMs,
            long pendingIdleTimeoutMs,
            int pendingClaimBatchSize,
            StreamMessageProcessor processor){
        RStream<String,String> stream = redissonClient.getStream(streamKey, StringCodec.INSTANCE);
        Map<StreamMessageId,Map<String,String>> messages = reclaimPendingMessages(
                stream,
                streamKey,
                groupName,
                consumerName,
                pendingClaimBatchSize,
                pendingIdleTimeoutMs
        );
        if (processMessages(messages,processor)){
            return true;
        }

        try {
            messages = stream.readGroup(
                    groupName,
                    consumerName,
                    StreamReadGroupArgs.neverDelivered()
                            .count(count)
                            .timeout(Duration.ofMillis(blockTimeoutMs))
            );
        }catch (ClassCastException e){
            log.debug("Redisson 4.0.0 内部类型转换异常(空结果时触发)，等价于本批无消息: stream={},group={}",
                    streamKey,groupName);
        }

        if (messages == null || messages.isEmpty()){
            return false;
        }

        return processMessages(messages,processor);
    }

    private Map<StreamMessageId,Map<String,String>> reclaimPendingMessages(
            RStream<String,String>  stream,
            String streamKey,
            String groupName,
            String consumerName,
            int count,
            long pendingIdleTimeoutMs){
        if (pendingIdleTimeoutMs <= 0 || count <= 0){
            return Map.of();
        }

        String cursorKey = streamKey + ":" + groupName;
        StreamMessageId startId = streamReclaimCursors.getOrDefault(cursorKey,StreamMessageId.MIN);
        AutoClaimResult<String,String> result;
        try {
            result = stream.autoClaim(
                    groupName,
                    consumerName,
                    pendingIdleTimeoutMs,
                    TimeUnit.MILLISECONDS,
                    startId,
                    count
            );
        }catch (ClassCastException e){
            log.debug("Redisson 4.0.0 内部类型转换异常(无可回收消息):stream={},group={}",
                    streamKey,groupName);
            return Map.of();
        }

        StreamMessageId nextId = result.getNextId();
        if (nextId == null || StreamMessageId.MIN.equals(nextId)){
            streamReclaimCursors.remove(cursorKey);
        }else {
            streamReclaimCursors.put(cursorKey,nextId);
        }

        List<StreamMessageId> deletedIds = result.getDeletedIds();
        if (deletedIds != null && !deletedIds.isEmpty()){
            log.warn("Stream pending messages were trimed before reclaim : stream={},group={},ids={}",
                    streamKey,groupName,deletedIds);
        }

        Map<StreamMessageId,Map<String,String>> messages = result.getMessages();
        if (messages != null && !messages.isEmpty()){
            log.info("Reclaimed Redis Stream pending messages : stream={},group={},consumer={},count={}",
                    streamKey,groupName,consumerName,count);
        }
        return messages == null ? Map.of() : messages;
    }

    private boolean processMessages(
            Map<StreamMessageId,Map<String,String>> messages,
            StreamMessageProcessor processor){
        if (messages == null || messages.isEmpty()){
            return false;
        }
        for (Map.Entry<StreamMessageId,Map<String,String>> entry : messages.entrySet()){
            processor.process(entry.getKey(),entry.getValue());
        }

        return true;
    }

    public void createStreamGroup(String streamKey,String groupName){
        RStream<Object, Object> stream = redissonClient.getStream(streamKey, StringCodec.INSTANCE);
        try {
            stream.createGroup(StreamCreateGroupArgs.name(groupName).makeStream());
            log.info("创建Stream消费者组: stream={},group={}",streamKey,groupName);
        }catch (Exception e){
            if (e instanceof RedisException
                    && e.getMessage()!=null
                    && e.getMessage().contains("BUSYGROUP")){
                return;
            }
            log.warn("创建消费者组失败: stream={},group={},error={}",streamKey,groupName,e.getMessage());
        }
    }

    public String streamAdd(String streamKey, Map<String,String> message){
        return streamAdd(streamKey,message,0);
    }

    public String streamAdd(String streamKey,Map<String,String> message,int maxLen){
        RStream<String, String> stream = redissonClient.getStream(streamKey, StringCodec.INSTANCE);
        StreamAddArgs<String, String> args = StreamAddArgs.entries(message);
        if (maxLen > 0){
            args.trimNonStrict().maxLen(maxLen);
        }
        StreamMessageId messageId = stream.add(args);
        log.debug("发送 Stream 消息: stream={},messageId={},maxLen={}",streamKey,messageId,maxLen);
        return messageId.toString();
    }

    public Map<StreamMessageId,Map<String,String>> streamReadGroup(
            String streamKey,String groupName,String consumerName,int count){
        RStream<String, String> stream = redissonClient.getStream(streamKey, StringCodec.INSTANCE);
        return stream.readGroup(groupName,consumerName,
                StreamReadGroupArgs.neverDelivered().count(count));
    }

    public void streamAck(String streamKey,String groupName,StreamMessageId... ids){
        RStream<Object, Object> stream = redissonClient.getStream(streamKey, StringCodec.INSTANCE);
        stream.ack(groupName,ids);
    }

    public long streamLen(String streamKey){
        RStream<Object, Object> stream = redissonClient.getStream(streamKey, StringCodec.INSTANCE);
        return stream.size();
    }

    public RAtomicLong getAtomicLong(String key){
        return redissonClient.getAtomicLong(key);
    }

    public long increment(String key){
        return redissonClient.getAtomicLong(key).incrementAndGet();
    }

    public long decrement(String key){
        return redissonClient.getAtomicLong(key).decrementAndGet();
    }

    public <T> void listRightPush(String key,T value){
        RList<Object> list = redissonClient.getList(key);
        list.add(value);
    }

    public <T> List<T> listGetAll(String key){
        RList<Object> list = redissonClient.getList(key);
        return (List<T>) list.readAll();
    }

    public RedissonClient getClient(){
        return redissonClient;
    }

    public long deleteByPattern(String pattern){
        RKeys keys = redissonClient.getKeys();
        return keys.deleteByPattern(pattern);
    }

    public Iterable<String> findKeysByPattern(String pattern){
        RKeys keys = redissonClient.getKeys();
        return keys.getKeys(KeysScanOptions.defaults().pattern(pattern));
    }

}
