#!/usr/bin/env python3
"""假 AudioSocket 服务（media stub）

用途：不启动 Java 侧时，单独验证 Asterisk 的 AudioSocket 媒体通路与并发能力。
Asterisk 侧 channel driver 会在接通后连到本服务，本服务按帧接收音频，可选原样回环。

帧格式（AudioSocket）：1 字节 type（0x01=audio, 0x00=hangup 等）、2 字节大端长度、N 字节负载。
负载默认是 8kHz 16bit 单声道 slin，每帧约 20ms = 160 样本 = 320 字节。

用法：
    python3 media_stub.py                 # 监听 0.0.0.0:8091，只统计不回环
    python3 media_stub.py --echo          # 回环，模拟回声，便于验证双向音频
    python3 media_stub.py --port 18091    # 换端口（Asterisk 侧 MediaHost/端口要同步改）
"""
import argparse
import asyncio
import time

stats = {"conns": 0, "active": 0, "frames": 0, "bytes": 0, "start": time.time()}
args = None


async def handle(reader, writer):
    peer = writer.get_extra_info("peername")
    stats["conns"] += 1
    stats["active"] += 1
    frames = 0
    try:
        while True:
            hdr = await reader.readexactly(3)
            ftype = hdr[0]
            length = int.from_bytes(hdr[1:3], "big")
            payload = await reader.readexactly(length) if length else b""
            frames += 1
            stats["frames"] += 1
            stats["bytes"] += length
            if args.echo and ftype == 0x01 and payload:
                writer.write(hdr + payload)
                await writer.drain()
    except (asyncio.IncompleteReadError, ConnectionResetError, BrokenPipeError):
        pass
    finally:
        stats["active"] -= 1
        print("[stub] %s closed, frames=%d total_conns=%d active=%d"
              % (peer, frames, stats["conns"], stats["active"]), flush=True)
        try:
            writer.close()
        except Exception:
            pass


async def reporter():
    while True:
        await asyncio.sleep(10)
        el = time.time() - stats["start"]
        print("[stub] t=%.0fs conns=%d active=%d frames=%d bytes=%d"
              % (el, stats["conns"], stats["active"], stats["frames"], stats["bytes"]), flush=True)


async def main():
    srv = await asyncio.start_server(handle, args.host, args.port)
    print("[stub] listening on %s:%d echo=%s" % (args.host, args.port, args.echo), flush=True)
    await asyncio.gather(srv.serve_forever(), reporter())


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("--host", default="0.0.0.0")
    p.add_argument("--port", type=int, default=8091)
    p.add_argument("--echo", action="store_true", help="把收到的音频帧原样回给 Asterisk")
    args = p.parse_args()
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        print("\n[stub] stopped. %s" % stats)
