// 模拟 RustFS 预签名 URL 的 HEAD 响应：Content-Length + ETag(=内容 md5)，可切 403
const http = require('http')
const crypto = require('crypto')

const files = {
  '/same.wav': Buffer.from('ID3 same content 0001'),
  '/changed.wav': Buffer.from('ID3 changed content 0002 diff'),
  '/samesize.wav': Buffer.from('ID3 same content 0004') // 与本地 same.wav 等长但内容不同
}
const denyHead = process.env.DENY_HEAD === '1'

const server = http.createServer((req, res) => {
  const body = files[req.url]
  if (!body) {
    res.writeHead(404).end()
    return
  }
  if (req.method === 'HEAD' && denyHead) {
    res.writeHead(403).end()
    return
  }
  const md5 = crypto.createHash('md5').update(body).digest('hex')
  res.writeHead(200, {
    'Content-Type': 'audio/mpeg',
    'Content-Length': String(body.length),
    ETag: `"${md5}"`
  })
  res.end(req.method === 'HEAD' ? undefined : body)
})

server.listen(18888, '127.0.0.1', () => console.log('head-server on 18888'))
