package com.zl.d76.history.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 消息表 {@code chat_message} 的 MyBatis-Plus 持久化对象。
 *
 * <p><b>D76-R2／DEF-02</b>：冗余 {@code tenantId}／{@code deptId} 与所属会话一致，
 * 由服务端在写入时从可信上下文带入。冗余目的：消息侧存在「仅按 sessionId 直查」的
 * 读位点（上下文窗口、分页、取号），冗余列让位点自身可带租户条件，
 * 不把隔离责任全部压在调用顺序上。{@code NULL}＝未归属，读取路径 fail-closed。</p>
 */
@Data
@NoArgsConstructor
@TableName("chat_message")
public class HistoryMessagePO {

    /** 代理主键，数据库自增。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String sessionId;

    private String ownerId;

    /** 归属租户（与会话一致；null=未归属，禁读）。 */
    private String tenantId;

    /** 归属部门（与会话一致；可空）。 */
    private String deptId;

    private Integer sequenceNo;

    private String role;

    private String content;

    private String status;

    private String modelName;

    private String errorCode;

    private String errorMessage;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
