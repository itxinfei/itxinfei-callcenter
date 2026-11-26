<script setup lang="ts">
import { computed, reactive, watch } from 'vue'
import { message } from 'ant-design-vue'
import { groupLeaves, menuTree } from '@/consts/menu'
import {
  DEFAULT_PREFS,
  MAX_FAVORITES,
  navPrefs,
  resetNavPrefs,
  saveNavPrefs,
  type NavPrefs
} from '@/composables/useNavPrefs'

const props = defineProps<{ open: boolean }>()
const emit = defineEmits<{ (event: 'close'): void }>()

const draft = reactive<NavPrefs>({ expand: 'current', collapsed: false, favorites: [] })

watch(
  () => props.open,
  (open) => {
    if (!open) return
    draft.expand = navPrefs.expand
    draft.collapsed = navPrefs.collapsed
    draft.favorites = [...navPrefs.favorites]
  }
)

const favoriteOptions = computed(() =>
  menuTree
    .map((group) => ({
      label: group.title,
      options: groupLeaves(group).map((leaf) => ({ label: leaf.title, value: leaf.path }))
    }))
    .filter((group) => group.options.length > 0)
)

function onFavoritesChange(value: string[]) {
  if (value.length > MAX_FAVORITES) {
    draft.favorites = value.slice(0, MAX_FAVORITES)
    message.warning(`常用菜单最多 ${MAX_FAVORITES} 个`)
  }
}

function onSave() {
  if (draft.favorites.length > MAX_FAVORITES) {
    message.warning(`常用菜单最多 ${MAX_FAVORITES} 个`)
    return
  }
  saveNavPrefs({ expand: draft.expand, collapsed: draft.collapsed, favorites: [...draft.favorites] })
  message.success('导航设置已保存')
  emit('close')
}

function onReset() {
  resetNavPrefs()
  draft.expand = DEFAULT_PREFS.expand
  draft.collapsed = DEFAULT_PREFS.collapsed
  draft.favorites = [...DEFAULT_PREFS.favorites]
  message.success('已恢复默认导航设置')
}
</script>

<template>
  <a-drawer
    :open="open"
    title="导航设置"
    width="360"
    placement="right"
    @close="emit('close')"
  >
    <a-form layout="vertical" class="navset">
      <a-form-item label="侧栏宽度">
        <a-radio-group v-model:value="draft.collapsed">
          <a-radio :value="false">展开（240px）</a-radio>
          <a-radio :value="true">收起为图标条（64px）</a-radio>
        </a-radio-group>
        <p class="navset__hint">
          收起后只留分组图标，点图标即展开侧栏并打开该组；手机端（≤900px）固定用抽屉。
        </p>
      </a-form-item>

      <a-form-item label="分组展开方式">
        <a-radio-group v-model:value="draft.expand">
          <a-radio value="current">只展开当前分组</a-radio>
          <a-radio value="all">全部分组展开</a-radio>
        </a-radio-group>
        <p class="navset__hint">只影响侧栏里分组的默认展开状态，点分组标题可随时切换。</p>
      </a-form-item>

      <a-form-item :label="`常用菜单（最多 ${MAX_FAVORITES} 个）`">
        <a-select
          v-model:value="draft.favorites"
          mode="multiple"
          :options="favoriteOptions"
          placeholder="选择常用的页面"
          :allow-clear="true"
          @change="onFavoritesChange"
        />
        <p class="navset__hint">常用项固定在侧栏顶部，带星标。</p>
      </a-form-item>
    </a-form>

    <template #footer>
      <div class="navset__footer">
        <a-button type="text" @click="onReset">重置</a-button>
        <a-button type="primary" @click="onSave">保存</a-button>
      </div>
    </template>
  </a-drawer>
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
