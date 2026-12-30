<script setup lang="ts">
/* JSON 源码页签：整份节点数组的文本编辑 */
const jsonText = defineModel<string>('jsonText', { required: true })
</script>

<template>
            <div class="json-panel">
              <div class="json-panel__hint">
                直接编辑完整节点数组，适合批量修改或粘贴历史流程。保存前会校验开始节点、编码唯一和连线目标。
              </div>
              <el-input type="textarea" v-model="jsonText" :rows="24" class="json-input" spellcheck="false" />
            </div>
</template>

<style scoped lang="less">
.json-panel__hint {
  margin-bottom: var(--xf-gap);
  color: var(--xf-text-2);
  font-size: var(--xf-font-sm);
}

.json-input {
  font-family: 'JetBrains Mono', Consolas, monospace;
  font-size: var(--xf-font-sm);
}
</style>
