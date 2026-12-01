<template>
  <section class="page">
    <header class="page-header">
      <div>
        <div class="eyebrow">STAGE 01 · FOUNDATION</div>
        <h1>经营驾驶舱</h1>
        <p class="muted">
          当前已完成身份、部门、角色和审计基础。经营指标将在项目与流水模块完成后接入。
        </p>
      </div>
    </header>

    <div class="status-grid">
      <article class="panel accent">
        <span class="status-dot ready" />
        <h2>安全会话</h2>
        <p>服务端会话、CSRF、登录锁定和首次改密门控已启用。</p>
      </article>
      <article class="panel">
        <span class="status-dot ready" />
        <h2>组织权限</h2>
        <p>部门成员关系、主部门与四类经营角色已经纳入后端校验。</p>
      </article>
      <article class="panel">
        <span class="status-dot pending" />
        <h2>经营核算</h2>
        <p>项目、合同、发票、成本、月度结账和驾驶舱指标将在后续阶段实现。</p>
      </article>
    </div>

    <section class="panel">
      <div class="section-heading">
        <div>
          <h2>当前账号</h2>
          <p class="muted">权限由系统角色和经营业务角色共同组成。</p>
        </div>
      </div>
      <dl class="definition-grid">
        <div>
          <dt>账号</dt>
          <dd>{{ auth.user?.username }}</dd>
        </div>
        <div>
          <dt>系统管理员</dt>
          <dd>{{ auth.user?.systemAdmin ? '是' : '否' }}</dd>
        </div>
        <div>
          <dt>业务角色</dt>
          <dd>{{ auth.user?.businessRoles.length || 0 }} 项</dd>
        </div>
        <div>
          <dt>所属部门</dt>
          <dd>{{ auth.user?.departments.map((item) => item.name).join('、') || '未分配' }}</dd>
        </div>
      </dl>
    </section>
  </section>
</template>

<script setup lang="ts">
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
</script>
