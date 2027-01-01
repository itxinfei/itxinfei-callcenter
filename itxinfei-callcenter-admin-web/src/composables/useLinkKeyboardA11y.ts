/**
 * 行内操作链接的键盘可达性。
 *
 * 列表/卡片里的「编辑 / 删除 / 详情」都是 <a @click> 这类没有 href 的锚点：
 * 浏览器视为非交互元素，Tab 聚焦不到，回车也不触发。这里统一补
 * role=button + tabindex=0，并把 Enter / Space 映射成 click。
 *
 * 只处理 a:not([href])：router-link 渲染出来带 href，不受影响。
 * 动态渲染的节点用 MutationObserver 兜住（新节点没有 data-kbd 标记）。
 */
const MARK = 'data-kbd'

function patchNode(root: ParentNode) {
  root.querySelectorAll?.<HTMLElement>(`a:not([href]):not([${MARK}])`).forEach((el) => {
    el.setAttribute(MARK, '1')
    el.setAttribute('role', 'button')
    el.setAttribute('tabindex', '0')
  })
}

export function enableLinkKeyboardA11y() {
  patchNode(document)

  const observer = new MutationObserver((records) => {
    records.forEach((record) => {
      record.addedNodes.forEach((node) => {
        if (node.nodeType === 1) patchNode(node as unknown as ParentNode)
      })
    })
  })
  observer.observe(document.body, { childList: true, subtree: true })

  document.addEventListener('keydown', (event) => {
    if (event.key !== 'Enter' && event.key !== ' ') return
    const target = event.target as HTMLElement | null
    if (!target || target.tagName !== 'A') return
    if (target.hasAttribute('href') || !target.hasAttribute(MARK)) return
    event.preventDefault()
    target.click()
  })

  return () => {
    observer.disconnect()
  }
}
