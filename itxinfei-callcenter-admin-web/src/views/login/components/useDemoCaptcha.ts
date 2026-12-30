import { ref } from 'vue'

/**
 * 演示构建（vite --mode demo，VITE_DEMO=true）的纯前端 canvas 图形验证码。
 * 弱校验，仅满足「必须手动输入」的演示交互；生产构建不渲染、不校验。
 */
const DEMO_CODE_CHARS = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789'

export function useDemoCaptcha() {
  const input = ref('')
  const canvasRef = ref<HTMLCanvasElement | null>(null)
  const code = ref('')
  const message = ref('')
  const ok = ref(false)

  function genCode(): string {
    let s = ''
    for (let i = 0; i < 4; i++) {
      s += DEMO_CODE_CHARS.charAt(Math.floor(Math.random() * DEMO_CODE_CHARS.length))
    }
    return s
  }

  function draw(): void {
    const canvas = canvasRef.value
    if (!canvas) return
    const ctx = canvas.getContext('2d')
    if (!ctx) return
    const w = canvas.width
    const h = canvas.height
    ctx.clearRect(0, 0, w, h)
    const bg = ctx.createLinearGradient(0, 0, w, h)
    bg.addColorStop(0, '#f1f5f9')
    bg.addColorStop(1, '#e2e8f0')
    ctx.fillStyle = bg
    ctx.fillRect(0, 0, w, h)
    for (let i = 0; i < 4; i++) {
      ctx.strokeStyle = 'rgba(100,116,139,' + (0.25 + Math.random() * 0.25) + ')'
      ctx.lineWidth = 1
      ctx.beginPath()
      ctx.moveTo(Math.random() * w, Math.random() * h)
      ctx.lineTo(Math.random() * w, Math.random() * h)
      ctx.stroke()
    }
    for (let j = 0; j < 26; j++) {
      ctx.fillStyle = 'rgba(71,85,105,' + (0.2 + Math.random() * 0.3) + ')'
      ctx.beginPath()
      ctx.arc(Math.random() * w, Math.random() * h, 1, 0, Math.PI * 2)
      ctx.fill()
    }
    const step = w / 5
    for (let k = 0; k < 4; k++) {
      ctx.save()
      const x = step * (k + 1)
      const y = h / 2 + (Math.random() * 6 - 3)
      ctx.translate(x, y)
      ctx.rotate(((Math.random() * 44 - 22) * Math.PI) / 180)
      ctx.font = '700 ' + (22 + Math.floor(Math.random() * 5)) + 'px "Noto Sans SC", sans-serif'
      ctx.textAlign = 'center'
      ctx.textBaseline = 'middle'
      ctx.fillStyle = ['#1e3a8a', '#0f766e', '#9a3412', '#334155'][Math.floor(Math.random() * 4)]
      ctx.fillText(code.value.charAt(k), 0, 0)
      ctx.restore()
    }
  }

  function refresh(): void {
    code.value = genCode()
    input.value = ''
    message.value = ''
    ok.value = false
    draw()
  }

  function check(): boolean {
    const val = (input.value || '').trim()
    if (!val) {
      message.value = '请输入图形验证码（不区分大小写）'
      ok.value = false
      return false
    }
    if (val.toUpperCase() !== code.value) {
      refresh()
      message.value = '验证码错误，已刷新，请重新输入'
      ok.value = false
      return false
    }
    message.value = '验证码正确'
    ok.value = true
    return true
  }

  return { input, canvasRef, code, message, ok, refresh, check }
}
