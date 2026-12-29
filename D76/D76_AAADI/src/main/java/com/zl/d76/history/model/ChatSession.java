package com.zl.d76.history.model;

import com.zl.d76.history.model.SessionStatus;

import java.time.LocalDateTime;

/**
 * 对话会话领域模型：组织多条消息的业务实体。
 *
 * <p>会话绑定归属、场景与模板版本，之后场景不可更改；换角色必须新建会话，
 * 从结构上避免不同角色历史互相污染。</p>
 */
public class ChatSession {

    private Long id;

    private String sessionId;

    private String ownerId;

    /**
     * 归属租户（D76-R2／DEF-02）。只由服务端可信认证上下文写入；
     * {@code null} 表示未归属，读取路径一律拒绝，不等于公共可读。
     */
    private String tenantId;

    /** 归属部门（D76-R2／DEF-02，可空；用于审计与后续部门级隔离扩展）。 */
    private String deptId;

    private String scene;

    private String title;

    private String templateId;

    private int templateVersion;

    private SessionStatus status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime lastMessageAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getDeptId() {
        return deptId;
    }

    public void setDeptId(String deptId) {
        this.deptId = deptId;
    }

    public String getScene() {
        return scene;
    }

    public void setScene(String scene) {
        this.scene = scene;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTemplateId() {
        return templateId;
    }

    public void setTemplateId(String templateId) {
        this.templateId = templateId;
    }

    public int getTemplateVersion() {
        return templateVersion;
    }

    public void setTemplateVersion(int templateVersion) {
        this.templateVersion = templateVersion;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public void setStatus(SessionStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    public LocalDateTime getLastMessageAt() {
        return lastMessageAt;
    }

    public void setLastMessageAt(LocalDateTime lastMessageAt) {
        this.lastMessageAt = lastMessageAt;
    }
}
