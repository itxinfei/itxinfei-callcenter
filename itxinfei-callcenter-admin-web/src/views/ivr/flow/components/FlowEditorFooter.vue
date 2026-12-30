<script setup lang="ts">
/* 抽屉底部操作条：取消 / 保存流程 */
defineProps<{ saving: boolean }>()
</script>

<template>
        <div class="xf-drawer-footer">
          <el-button @click="$emit('cancel')">取消</el-button>
          <el-button v-permission="'CALL_ROUTER_CONFIG'" type="primary" :loading="saving" @click="$emit('save')">保存流程</el-button>
        </div>
</template>
