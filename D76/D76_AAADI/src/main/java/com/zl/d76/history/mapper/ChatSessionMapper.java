package com.zl.d76.history.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zl.d76.history.po.ChatSessionPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 会话表 Mapper。单表 CRUD 由 {@link BaseMapper} 提供，不额外编写 XML。
 */
@Mapper
public interface ChatSessionMapper extends BaseMapper<ChatSessionPO> {

    /**
     * 对会话父行加排他记录锁（X 锁），必须在事务内调用。
     *
     * <p>同一会话的所有写事务先在该父行上排队，序号分配因此被完全串行化；
     * 相比直接对消息表做 {@code SELECT MAX ... FOR UPDATE}（会产生间隙锁，
     * 并发插入时 InnoDB 报 1213 死锁），父行锁只锁已存在的唯一记录，不产生间隙锁。</p>
     *
     * <p><b>D76-R2／DEF-02</b>：锁位点增加 {@code AND tenant_id = #{tenantId}}
     * 可信租户条件——加锁动作本身就要求归属租户匹配，而不是「先按 sessionId 锁行、
     * 再在内存里比对租户」。SQL 的 {@code =} 对 {@code NULL} 恒不成立，因此
     * 未归属（迁移前遗留）会话在本位点即锁不到行，后续归属校验随之拒绝，
     * 构成 fail-closed 链条的第一环。</p>
     *
     * @param sessionId 业务会话标识
     * @param tenantId  服务端可信上下文租户；null／空由调用侧先行拒绝，不进入本查询
     */
    @Select("SELECT id FROM chat_session WHERE session_id = #{sessionId}"
            + " AND tenant_id = #{tenantId} FOR UPDATE")
    Long lockSessionForUpdate(@Param("sessionId") String sessionId,
                              @Param("tenantId") String tenantId);
}
