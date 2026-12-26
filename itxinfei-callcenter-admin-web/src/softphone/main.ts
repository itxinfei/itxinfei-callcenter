import {
  Invitation,
  Inviter,
  Registerer,
  RegistererState,
  SessionState,
  UserAgent,
  type InviterInviteOptions,
  type SessionDescriptionHandlerOptions
} from 'sip.js'

// DEC-18（2026-12-26）：独立页也走统一 Authorization 构造，前缀不再各写一遍
import { buildAuthorization } from '@/utils/auth'

interface ClientProfile {
  extension: string
  seatId: number
  seatNo: string
  seatName: string
  username: string
  password: string
  endpointId: string
  sipHost: string
  sipPort: number
  sipTransport: string
  context: string
  webrtcEnabled: boolean
  webEndpointId?: string
  webUsername?: string
  webPassword?: string
  webTransport?: string
  wsUrl?: string
  wssUrl?: string
  domain: string
  iceServers?: string[]
}

const $ = <T extends HTMLElement>(id: string) => document.getElementById(id) as T

const apiBase = $<HTMLInputElement>('apiBase')
const seatId = $<HTMLInputElement>('seatId')
const token = $<HTMLTextAreaElement>('token')
const loadBtn = $<HTMLButtonElement>('load')
const registerBtn = $<HTMLButtonElement>('register')
const callBtn = $<HTMLButtonElement>('call')
const answerBtn = $<HTMLButtonElement>('answer')
const hangupBtn = $<HTMLButtonElement>('hangup')
const target = $<HTMLInputElement>('target')
const useWss = $<HTMLInputElement>('useWss')
const online = $<HTMLSpanElement>('online')
const configHint = $<HTMLParagraphElement>('configHint')
const serverHint = $<HTMLSpanElement>('serverHint')
const callState = $<HTMLParagraphElement>('callState')
const log = $<HTMLPreElement>('log')
const remoteAudio = $<HTMLAudioElement>('remoteAudio')

let profile: ClientProfile | null = null
let ua: UserAgent | null = null
let registerer: Registerer | null = null
let session: Inviter | Invitation | null = null
let callTimer: number | undefined
let callStartedAt = 0

function writeLog(text: string) {
  const time = new Date().toLocaleTimeString('zh-CN', { hour12: false })
  log.textContent = `[${time}] ${text}\n${log.textContent}`.slice(0, 6000)
}

function setOnline(text: string, ok: boolean) {
  online.textContent = text
  online.className = `pill ${ok ? 'pill-on' : 'pill-off'}`
}

function setCallState(text: string) {
  callState.textContent = text
  if (text !== '通话中') {
    window.clearInterval(callTimer)
  }
}

function mediaOptions(): SessionDescriptionHandlerOptions {
  return {
    constraints: { audio: true, video: false }
  }
}

async function ensureMicrophone() {
  if (!navigator.mediaDevices?.getUserMedia) {
    throw new Error('当前浏览器不支持麦克风采集')
  }
  const stream = await Promise.race([
    navigator.mediaDevices.getUserMedia({ audio: true, video: false }),
    new Promise<MediaStream>((_, reject) =>
      window.setTimeout(() => reject(new Error('麦克风授权超时，请允许浏览器访问麦克风后重试')), 15000)
    )
  ])
  stream.getTracks().forEach((track) => track.stop())
}

function attachRemoteAudio(targetSession: Inviter | Invitation) {
  const sdh = (targetSession as unknown as { sessionDescriptionHandler?: { peerConnection?: RTCPeerConnection } })
    .sessionDescriptionHandler
  const pc = sdh?.peerConnection
  if (!pc) {
    writeLog('远端媒体处理器尚未就绪')
    return
  }
  pc.addEventListener('track', (event: RTCTrackEvent) => {
    const stream = event.streams[0]
    if (stream) {
      remoteAudio.srcObject = stream
      void remoteAudio.play().catch(() => writeLog('浏览器拦截自动播放，请点击页面后重试'))
    }
  })
}

function watchSession(targetSession: Inviter | Invitation) {
  targetSession.stateChange.addListener((state) => {
    writeLog(`会话状态：${state}`)
    if (state === SessionState.Established) {
      attachRemoteAudio(targetSession)
      callStartedAt = Date.now()
      window.clearInterval(callTimer)
      callTimer = window.setInterval(() => {
        const seconds = Math.floor((Date.now() - callStartedAt) / 1000)
        setCallState(`通话中 ${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`)
      }, 1000)
    }
    if (state === SessionState.Terminated) {
      session = null
      callBtn.disabled = false
      answerBtn.disabled = true
      hangupBtn.disabled = true
      window.clearInterval(callTimer)
      setCallState('已挂断')
    }
  })
}

async function loadProfile() {
  loadBtn.disabled = true
  try {
    const base = apiBase.value.trim().replace(/\/$/, '') || '/api'
    const id = seatId.value.trim()
    if (!id) throw new Error('坐席 ID 不能为空')
    if (!token.value.trim()) throw new Error('登录令牌不能为空')
    const res = await fetch(`${base}/itxinfei-callcenter-aster/seat/${id}/client-profile`, {
      method: 'POST',
      headers: {
        Authorization: buildAuthorization(token.value),
        'Content-Type': 'application/json'
      }
    })
    const body = await res.json()
    if (!res.ok || body.code !== 200 || !body.data) {
      throw new Error(body.message || `接口返回 ${res.status}`)
    }
    profile = body.data as ClientProfile
    configHint.textContent = `分机 ${profile.extension}，UDP ${profile.sipHost}:${profile.sipPort}，WebRTC ${
      profile.webrtcEnabled ? '已开启' : '未开启'
    }`
    serverHint.textContent = profile.wssUrl || profile.wsUrl || '未返回 WebSocket 地址'
    registerBtn.disabled = !(profile.webrtcEnabled && profile.webUsername && profile.webPassword)
    writeLog(`拿到接入配置：${profile.extension} / ${profile.webEndpointId || profile.endpointId}`)
  } catch (error) {
    profile = null
    registerBtn.disabled = true
    configHint.textContent = error instanceof Error ? error.message : String(error)
    writeLog(`拉取配置失败：${configHint.textContent}`)
  } finally {
    loadBtn.disabled = false
  }
}

async function register() {
  if (!profile) return
  if (!profile.webrtcEnabled || !profile.webUsername || !profile.webPassword) {
    writeLog('当前坐席没有可用的 WebRTC 端点')
    return
  }
  registerBtn.disabled = true
  try {
    if (ua) {
      await registerer?.unregister()
      await ua.stop()
      ua = null
    }
    const server = useWss.checked ? profile.wssUrl : profile.wsUrl
    if (!server) throw new Error('没有可用的 WebSocket 地址')
    const uri = UserAgent.makeURI(`sip:${profile.webUsername}@${profile.domain}`)
    if (!uri) throw new Error('WebRTC SIP URI 无效')

    ua = new UserAgent({
      uri,
      displayName: profile.extension,
      transportOptions: { server },
      authorizationUsername: profile.webUsername,
      authorizationPassword: profile.webPassword,
      sessionDescriptionHandlerFactoryOptions: {
        peerConnectionConfiguration: {
          iceServers: (profile.iceServers || []).map((url) => ({ urls: url }))
        }
      },
      delegate: {
        onInvite: (invitation: Invitation) => {
          writeLog(`收到来电：${invitation.remoteIdentity.uri.toString()}`)
          if (session && session.state !== SessionState.Terminated) {
            void invitation.reject()
            return
          }
          session = invitation
          watchSession(invitation)
          callBtn.disabled = true
          answerBtn.disabled = false
          hangupBtn.disabled = false
          setCallState('来电振铃')
          writeLog('来电振铃，等待接听')
        }
      }
    })
    ua.transport.stateChange.addListener((state) => writeLog(`传输状态：${state}`))
    await ua.start()
    registerer = new Registerer(ua)
    registerer.stateChange.addListener((state) => {
      const registered = state === RegistererState.Registered
      setOnline(registered ? `已注册 ${profile?.extension}` : `注册状态 ${state}`, registered)
      if (registered) {
        callBtn.disabled = false
      }
    })
    await registerer.register()
    writeLog(`已向 ${server} 发起注册，端点 ${profile.webEndpointId}`)
  } catch (error) {
    setOnline('注册失败', false)
    writeLog(`注册失败：${error instanceof Error ? error.message : String(error)}`)
    registerBtn.disabled = false
  }
}

async function call() {
  if (!ua || !profile) return
  const number = target.value.trim()
  if (!number) {
    writeLog('请输入被叫分机号')
    return
  }
  const uri = UserAgent.makeURI(`sip:${number}@${profile.domain}`)
  if (!uri) {
    writeLog('被叫 URI 无效')
    return
  }
  try {
    await ensureMicrophone()
    const inviter = new Inviter(ua, uri)
    session = inviter
    watchSession(inviter)
    inviter.sessionDescriptionHandlerOptions = mediaOptions()
    callBtn.disabled = true
    answerBtn.disabled = true
    hangupBtn.disabled = false
    setCallState(`呼叫 ${number}`)
    const options: InviterInviteOptions = { sessionDescriptionHandlerOptions: mediaOptions() }
    await inviter.invite(options)
    writeLog(`已呼叫 ${number}`)
  } catch (error) {
    session = null
    writeLog(`呼叫失败：${error instanceof Error ? error.message : String(error)}`)
    callBtn.disabled = false
    answerBtn.disabled = true
    hangupBtn.disabled = true
    setCallState('呼叫失败')
  }
}

async function answer() {
  const active = session
  if (!active || !(active instanceof Invitation)) return
  answerBtn.disabled = true
  try {
    await ensureMicrophone()
    await active.accept({ sessionDescriptionHandlerOptions: mediaOptions() })
    writeLog('已接听来电')
  } catch (error) {
    writeLog(`接听失败：${error instanceof Error ? error.message : String(error)}`)
    answerBtn.disabled = false
  }
}

function hangup() {
  const active = session
  if (!active) return
  session = null
  if (active.state === SessionState.Established) {
    void active.bye().catch((error: unknown) => writeLog(`挂断失败：${String(error)}`))
  } else if (active instanceof Inviter) {
    void active.cancel().catch((error: unknown) => writeLog(`取消呼叫失败：${String(error)}`))
  } else {
    void active.reject().catch((error: unknown) => writeLog(`拒接失败：${String(error)}`))
  }
  callBtn.disabled = false
  answerBtn.disabled = true
  hangupBtn.disabled = true
  setCallState('已挂断')
}

loadBtn.addEventListener('click', () => void loadProfile())
registerBtn.addEventListener('click', () => void register())
callBtn.addEventListener('click', () => void call())
answerBtn.addEventListener('click', () => void answer())
hangupBtn.addEventListener('click', hangup)

const params = new URLSearchParams(location.search)
if (params.get('api')) apiBase.value = params.get('api')!
if (params.get('seatId')) seatId.value = params.get('seatId')!
// 令牌不再用 ?token= 传：query 会进浏览器历史、nginx access log、Referer。
// 改为 #token=（fragment 不随请求发出）或本地存储；页面仍保留手工粘贴框。
const hashParams = new URLSearchParams(location.hash.startsWith('#') ? location.hash.slice(1) : '')
const storedToken = sessionStorage.getItem('itxinfei-callcenter_softphone_token')
const incomingToken = hashParams.get('token') ?? storedToken
if (incomingToken) {
  token.value = incomingToken
  sessionStorage.setItem('itxinfei-callcenter_softphone_token', incomingToken)
}
// 本地 http 页面默认走 ws，避免自签 wss 证书直接 1006；生产 https 页面默认走 wss。
// 需要强制指定时用 ?wss=1 或 ?wss=0。
const wssParam = params.get('wss')
useWss.checked = wssParam === '1' || (wssParam !== '0' && location.protocol === 'https:')
writeLog('H5 软电话就绪；先拉取配置，再注册。')
