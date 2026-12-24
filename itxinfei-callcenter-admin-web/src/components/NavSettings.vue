<script setup lang="ts">
import { reactive, watch } from 'vue'
import { ElMessage as message } from 'element-plus'
import {
  DEFAULT_PREFS,
  navPrefs,
  resetNavPrefs,
  saveNavPrefs,
  type NavPrefs
} from '@/composables/useNavPrefs'
import { useViewport } from '@/composables/useViewport'

const { isMobile } = useViewport()

const props = defineProps<{ open: boolean }>()
const emit = defineEmits<{ (event: 'close'): void }>()

const draft = reactive<NavPrefs>({ expand: 'current', collapsed: false })

watch(
  () => props.open,
  (open) => {
    if (!open) return
    draft.expand = navPrefs.expand
    draft.collapsed = navPrefs.collapsed
  }
)

function onSave() {
  saveNavPrefs({ expand: draft.expand, collapsed: draft.collapsed })
  message.success('导航设置已保存')
  emit('close')
}

function onReset() {
  resetNavPrefs()
  draft.expand = DEFAULT_PREFS.expand
  draft.collapsed = DEFAULT_PREFS.collapsed
  message.success('已恢复默认导航设置')
}
</script>

<template>
  <el-drawer
 title="导航设置"
    :size="isMobile ? '100%' : 480"
 placement="right"
    @close="emit('close')"
   :model-value="open">
    <el-form label-position="top" class="navset">
      <el-form-item label="侧栏宽度">
        <el-radio-group v-model="draft.collapsed">
          <el-radio :value="false">展开（240px）</el-radio>
          <el-radio :value="true">收起为图标条（64px）</el-radio>
        </el-radio-group>
        <p class="navset__hint">
          收起后只留分组图标，点图标即展开侧栏并打开该组；手机端（≤900px）固定用抽屉。
        </p>
      </el-form-item>

      <el-form-item label="分组展开方式">
        <el-radio-group v-model="draft.expand">
          <el-radio value="current">只展开当前分组</el-radio>
          <el-radio value="all">全部分组展开</el-radio>
        </el-radio-group>
        <p class="navset__hint">只影响侧栏里分组的默认展开状态，点分组标题可随时切换。</p>
      </el-form-item>
    </el-form>

    <template #footer>
      <div class="navset__footer">
        <el-button type="text" @click="onReset">重置</el-button>
        <el-button type="primary" @click="onSave">保存</el-button>
      </div>
    </template>
  </el-drawer>
</template>

<style scoped lang="less">
.navset__hint {
  margin: var(--xf-gap-2xs) 0 0;
  font-size: var(--xf-font-xs);
  line-height: 18px;
  color: var(--xf-text-3);
}

.navset__footer {
  display: flex;
  justify-content: flex-end;
  gap: var(--xf-gap-xs);
}
</style>
