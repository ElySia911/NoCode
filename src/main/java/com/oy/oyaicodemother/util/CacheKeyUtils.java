package com.oy.oyaicodemother.util;

import cn.hutool.crypto.digest.DigestUtil;
import cn.hutool.json.JSONUtil;

/**
 * 缓存key生成工具类：把对象转换成一个固定长度32的MD5字符串，用作缓存key
 */
public class CacheKeyUtils {

    /**
     * 根据对象生成缓存Key
     *
     * @param obj 要生成key的对象
     * @return MD5哈希后的缓存key
     */
    public static String generateKey(Object obj) {
        //如果用一个空值请求缓存，假设缓存中没有这个空值的缓存，就会导致请求打到数据库，所以这里返回一个固定的空值key，避免缓存穿透
        if (obj == null) {
            return DigestUtil.md5Hex("null");
        }

        // 先转json，再转MD5
        String jsonStr = JSONUtil.toJsonStr(obj);//只要对象的字段值相同，转成json后字符串也相同
        return DigestUtil.md5Hex(jsonStr);//将md5是因为json字符串可能很长会占用内存，用md5压缩成固定32位字符串
    }
}

//我这里构造的缓存之所以不根据AppQueryRequest对象的哈希值生成key，而是根据对象内容生成key，是因为：
// 1. Java对象 默认的 hashCode() 是基于内存地址计算的，同样的查询条件，两次请求进来是两个不同的对象，内存地址不同，哈希值不同，缓存永远无法命中
// 2. 即使重写了 hashCode()，哈希冲突风险存在：哈希值是有限的（int 范围），不同内容的对象可能产生相同的哈希值（哈希冲突），两个不同的查询条件对应同一个缓存 Key，导致第2页查询返回第1页的数据，缓存数据错乱
// 之所以选择JSON + MD5 的方式来构造缓存key：只要字段值相同，JSON 字符串就完全相同，与内存地址无关。MD5：是内容摘要算法，相同输入必然得到相同输出，不同输入极难碰撞
//总结：哈希值依赖内存地址，同一查询条件每次哈希值不同，缓存永远命中不了。MD5 只依赖内容，相同内容永远得到相同结果，才能保证缓存正确命中。