import { onBeforeUnmount, onMounted, ref } from 'vue'

/** 与 BasicLayout 侧栏抽屉保持一致：≤900px 视为窄屏 */
export function useViewport(breakpoint = 900) {
  const isMobile = ref(window.innerWidth <= breakpoint)

  function syncViewport() {
    isMobile.value = window.innerWidth <= breakpoint
  }

  onMounted(() => {
    syncViewport()
    window.addEventListener('resize', syncViewport)
  })
  onBeforeUnmount(() => window.removeEventListener('resize', syncViewport))

  return { isMobile }
}
