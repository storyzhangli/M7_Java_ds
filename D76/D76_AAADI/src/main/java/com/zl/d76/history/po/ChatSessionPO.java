package com.zl.d76.history.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.zl.d76.history.model.ChatSession;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 会话表 {@code chat_session} 的 MyBatis-Plus 持久化对象。
 *
 * <p>PO 只负责与数据库行映射，不直接暴露给 Controller；与领域模型
 * {@link ChatSession} 之间由服务层转换。</p>
 *
 * <p><b>D76-R2／DEF-02</b>：新增 {@code tenantId}／{@code deptId} 两列映射。
 * 二者是<b>服务端归属事实</b>，只能来自可信认证上下文（{@code AuthContext}）
 * 或服务端常量，永不由请求体／请求头提供；{@code NULL} 语义为「未归属」，
 * 读取路径一律拒绝（fail-closed），不视为公共可读。</p>
 */
@Data
@NoArgsConstructor
@TableName("chat_session")
public class ChatSessionPO {

    /** 代理主键，数据库自增。 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String sessionId;

    private String ownerId;

    /** 归属租户（可信上下文写入；null=未归属，禁读）。 */
    private String tenantId;

    /** 归属部门（可信上下文写入；可空，仅作审计与后续部门级隔离扩展）。 */
    private String deptId;

    private String scene;

    private String title;

    private String templateId;

    private Integer templateVersion;

    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime lastMessageAt;
}
