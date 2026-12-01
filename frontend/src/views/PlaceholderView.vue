<template>
  <section class="page">
    <header class="page-header">
      <div>
        <div class="eyebrow">ROADMAP</div>
        <h1>{{ title }}</h1>
        <p class="muted">{{ description }}</p>
      </div>
    </header>
    <section class="panel empty-state">
      <strong>模块尚未开放</strong>
      <p>该入口已纳入首版范围，将在基础权限与主数据稳定后启用。</p>
    </section>
  </section>
</template>

<script setup lang="ts">
defineProps<{
  title: string
  description: string
}>()
</script>
