<template>
  <div class="pet-shell" v-loading="loading">
    <header class="pet-heading">
      <div>
        <h1>{{ title }}</h1>
        <p v-if="description">{{ description }}</p>
      </div>
      <div class="pet-actions"><slot name="action" /></div>
    </header>
    <slot />
  </div>
</template>
<script setup>
defineProps({ title: String, description: String, loading: Boolean })
</script>
<style lang="scss">
.pet-shell {
  --pet-accent: var(--brand-orange-deep);
  --pet-ink: var(--brand-ink);
  --pet-muted: var(--brand-muted);
  --pet-line: var(--brand-line);
  min-height: calc(100vh - var(--brand-header-height));
  padding: clamp(16px, 3.1vw, 38px);
  max-width: 1570px;
  margin-inline: auto;
  color: var(--pet-ink);
}
.pet-heading {display:flex;align-items:end;justify-content:space-between;gap:16px;margin:0 auto 25px}
.pet-heading h1 {font-weight:760;font-size:clamp(27px,3.25vw,42px);letter-spacing:-.04em;margin:0 0 7px}
.pet-heading p {font-size:14px;line-height:1.65;color:var(--pet-muted);margin:0}
.pet-actions,.pet-toolbar {display:flex;align-items:center;gap:8px;flex-wrap:wrap}
.pet-panel {background:var(--brand-surface);border:1px solid var(--pet-line);border-radius:17px;padding:20px;margin:0 0 18px;min-width:0;box-shadow:var(--brand-shadow)}
.pet-panel h2 {font-size:19px;margin:0 0 14px;color:var(--pet-ink)}
.pet-panel h3 {font-size:15px;margin:16px 0 10px}
.pet-toolbar {justify-content:space-between;margin-bottom:14px}
.pet-toolbar h2 {margin:0}
.pet-grid {display:grid;grid-template-columns:repeat(auto-fit,minmax(195px,1fr));gap:14px}
.pet-two {display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:16px}
.pet-filter {width:min(280px,100%)}
.pet-code {font-family:ui-monospace,monospace;font-size:12px;overflow-wrap:anywhere}
.pet-soft {color:var(--brand-muted);font-size:13px;line-height:1.55}
.pet-row-actions {display:flex;gap:1px;flex-wrap:wrap;align-items:center}
.pet-row-actions .el-button {margin-left:0!important}
.pet-chip {display:inline-flex;align-items:center;padding:4px 9px;border-radius:99px;background:#f1ece8;color:#604c42;font-size:12px;font-weight:620;white-space:nowrap}
.pet-chip.is-green {background:#e7f2e9;color:#286047}
.pet-chip.is-amber {background:#fff0d7;color:#854900}
.pet-chip.is-red {background:#fbe9e6;color:#873934}
.pet-chip.is-blue {background:#fff0e3;color:#943c16}
@media(max-width:850px){
  .pet-two {grid-template-columns:1fr}
  .pet-heading {align-items:start;flex-direction:column}
  .pet-panel {padding:14px}
}
</style>
