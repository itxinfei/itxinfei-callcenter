import dayjs from 'dayjs'

/** 流程更新时间展示：空值给短横，非法值原样返回 */
export function formatTime(value?: string) {
  if (!value) return '—'
  const parsed = dayjs(value)
  return parsed.isValid() ? parsed.format('YYYY-MM-DD HH:mm:ss') : value
}

/** 流程编辑器节点：字段随节点类型动态增减，统一按宽松对象处理 */
export type EditorNode = Record<string, any>

/** 节点详情里动态字段的表单描述 */
export interface FieldSchema {
  key: string
  label: string
  kind?: 'text' | 'textarea' | 'number' | 'switch' | 'select'
  options?: Array<{ label: string; value: string | number }>
  placeholder?: string
  rows?: number
}

/** 可选节点类型清单 */
export const nodeTypes = [
  { value: 'answer', label: '放音问答' },
  { value: 'received', label: '收音节点' },
  { value: 'condition', label: '条件判断' },
  { value: 'intention', label: '意图识别' },
  { value: 'maxKB', label: '智能体问答' },
  { value: 'transfer', label: '转人工' },
  { value: 'say', label: '播放语音' },
  { value: 'service', label: 'HTTP 接口' },
  { value: 'script', label: '脚本' },
  { value: 'variable-assign', label: '变量赋值' },
  { value: 'extract', label: '参数提取' },
  { value: 'sentiment', label: '情绪识别' },
  { value: 'sms', label: '发送短信' },
  { value: 'childNodes', label: '子流程' },
  { value: 'hangup', label: '挂机' }
]

/** 各节点类型的动态字段 schema（未列出的类型没有专属字段） */
export const fieldSchemas: Record<string, FieldSchema[]> = {
  start: [
    { key: 'asr', label: 'ASR 模型', placeholder: '语音识别模型 ID' },
    { key: 'tts', label: 'TTS 模型', placeholder: '语音合成模型 ID' }
  ],
  answer: [
    { key: 'jqrask', label: '询问语', kind: 'textarea', rows: 3, placeholder: 'TTS 文本或变量；填录音文件名（如 ivr-welcome）直接播 Asterisk 录音' },
    { key: 'silenceDuration', label: '静默时长（秒）', kind: 'number' },
    { key: 'silenceSay', label: '静默提示语', kind: 'textarea', rows: 2 }
  ],
  received: [
    { key: 'jqrask', label: '收音提示语', kind: 'textarea', rows: 3, placeholder: 'TTS 文本或变量；填录音文件名（如 ivr-keypad-prompt）直接播 Asterisk 录音' },
    { key: 'end', label: '结束按键', placeholder: '默认 #' }
  ],
  say: [
    { key: 'play', label: '播放内容', kind: 'textarea', rows: 3, placeholder: 'TTS 文本或变量；填录音文件名（如 queue-busy）直接播 Asterisk 录音' },
    { key: 'result', label: '返回结果', placeholder: 'SPEL 表达式，可空' }
  ],
  maxKB: [
    { key: 'agent', label: '智能体 ID', placeholder: '选择智能体编码或 ID' },
    { key: 'issue', label: '提问内容', kind: 'textarea', rows: 3, placeholder: '${last_msg}' },
    { key: 'failResult', label: '失败兜底', kind: 'textarea', rows: 2 },
    { key: 'reChat', label: '允许重新对话', kind: 'switch' }
  ],
  transfer: [
    { key: 'queueName', label: '队列名称', placeholder: '例如 tenant1_queue' },
    { key: 'ringTime', label: '响铃超时（秒）', kind: 'number' },
    { key: 'startAnswer', label: '转接提示语', kind: 'textarea', rows: 2, placeholder: 'TTS 文本；填录音文件名（如 ivr-transfer-prompt）直接播 Asterisk 录音' }
  ],
  hangup: [{ key: 'message', label: '挂机语', kind: 'textarea', rows: 2, placeholder: 'TTS 文本；填录音文件名（如 ivr-bye-prompt）直接播 Asterisk 录音' }],
  sms: [
    { key: 'smsCode', label: '短信模板编码' },
    { key: 'phone', label: '手机号表达式', placeholder: '${phone}' }
  ],
  service: [
    { key: 'method', label: '请求方式', kind: 'select', options: [
      { label: 'GET', value: 'GET' },
      { label: 'POST', value: 'POST' },
      { label: 'PUT', value: 'PUT' },
      { label: 'DELETE', value: 'DELETE' }
    ] },
    { key: 'url', label: '请求地址', placeholder: 'https://...' },
    { key: 'result', label: '结果键名' },
    { key: 'playWait', label: '等待提示语', kind: 'textarea', rows: 2 }
  ],
  script: [
    { key: 'scriptType', label: '脚本类型', placeholder: 'groovy / javascript' },
    { key: 'script', label: '脚本内容', kind: 'textarea', rows: 5 }
  ],
  childNodes: [
    { key: 'issue', label: '用户问题', kind: 'textarea', rows: 2 },
    { key: 'intentCode', label: '子流程编码' },
    { key: 'intentName', label: '子流程名称' }
  ],
  intention: [
    { key: 'question', label: '识别问题', kind: 'textarea', rows: 2, placeholder: '${last_msg}' },
    { key: 'history', label: '历史上下文', kind: 'textarea', rows: 2 }
  ],
  condition: [],
  'variable-assign': [
    { key: 'variables', label: '变量列表（JSON）', kind: 'textarea', rows: 5, placeholder: '[{"key":"var","val":"#last_msg"}]' }
  ],
  extract: [
    { key: 'text', label: '原始文本', placeholder: '${last_msg}' },
    { key: 'keys', label: '提取参数（JSON）', kind: 'textarea', rows: 5, placeholder: '{"姓名":"客户姓名"}' }
  ],
  sentiment: [
    { key: 'model', label: '情绪模型' },
    { key: 'message', label: '判断语句', kind: 'textarea', rows: 3 }
  ]
}
