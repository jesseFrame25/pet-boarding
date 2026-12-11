<template>
  <main class="auth-screen">
    <div class="auth-layout">
      <div class="auth-brand" aria-label="宠伴寄养">
        <div class="brand-orbit" aria-hidden="true"><img :src="icon" alt="" width="169" height="169"></div>
        <div class="auth-brand-text"><strong>宠伴寄养</strong><span>宠物寄养门店管理系统</span></div>
      </div>
      <section class="auth-panel">
        <img class="auth-mobile-mark" :src="icon" alt="宠伴寄养" width="50" height="50">
        <h1>{{ title }}</h1>
        <slot />
      </section>
    </div>
  </main>
</template>

<script setup>
defineProps({ title: { type: String, required: true } })
const icon = import.meta.env.BASE_URL + 'chongban-icon.png'
</script>

<style scoped>
.auth-screen {
  min-height: 100%;
  display: grid;
  place-items: center;
  padding: clamp(15px, 5vw, 64px);
  background: var(--brand-canvas);
  color: var(--brand-ink);
}
.auth-layout {
  display: grid;
  grid-template-columns: 1.08fr 1fr;
  max-width: 942px;
  width: 100%;
  min-height: 516px;
  background: var(--brand-surface);
  border: 1px solid var(--brand-line);
  border-radius: 28px;
  box-shadow: 0 24px 65px rgb(110 58 26 / 12%);
  overflow: hidden;
}
.auth-brand {
  min-width: 0;
  padding: 50px 24px;
  display: grid;
  place-content: center;
  justify-items: center;
  gap: 25px;
  position: relative;
  isolation: isolate;
  overflow: hidden;
  background: radial-gradient(circle at 18% 8%, #ffefdb, transparent 56%), linear-gradient(140deg, #ffe2c3, #ffb878);
  color: #552812;
}
.brand-orbit {
  display: grid;
  place-items: center;
  width: 228px;
  height: 228px;
  border: 1px solid rgb(157 72 24 / 12%);
  border-radius: 50%;
  background: rgb(255 249 236 / 45%);
  box-shadow: 0 0 0 17px rgb(255 247 232 / 22%), 0 0 0 38px rgb(255 247 232 / 15%);
}
.brand-orbit img { width: 169px; height: 169px; object-fit: contain; }
.auth-brand-text { display: grid; text-align: center; gap: 7px; }
.auth-brand-text strong { font-size: clamp(29px, 4vw, 43px); letter-spacing: .05em; }
.auth-brand-text span { font-size: 14px; color: #79462d; }
.auth-panel {
  align-self: center;
  width: 100%;
  padding: clamp(27px, 5vw, 60px);
}
.auth-panel h1 { font-size: 28px; margin: 0 0 25px; font-weight: 750; }
.auth-mobile-mark { display: none; }
.auth-panel :deep(.el-form-item) { margin-bottom: 20px; }
.auth-panel :deep(.el-form-item__label) { font-weight: 620; }
.auth-panel :deep(.el-form-item__label:before) { display: none; }
.auth-panel :deep(.el-input__wrapper) { min-height: 45px; }
.auth-panel :deep(.auth-submit) { width: 100%; min-height: 45px; }
.auth-panel :deep(.auth-link) { margin-top: 14px; color: var(--brand-orange-deep); }
.auth-panel :deep(.auth-code) { display: grid; grid-template-columns: 1fr 112px; gap: 10px; width: 100%; }
.auth-panel :deep(.auth-code img) { width: 112px; height: 45px; border-radius: 8px; object-fit: cover; cursor: pointer; }
@media (max-width: 690px) {
  .auth-layout { max-width: 430px; min-height: auto; grid-template-columns: 1fr; border-radius: 20px; }
  .auth-brand { display: none; }
  .auth-mobile-mark { display: block; margin-bottom: 14px; }
}
</style>
