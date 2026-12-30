<script setup lang="ts">
import { brandAsset } from '@/consts/brand'
import BrandMark from '@/components/BrandMark.vue'

const loginVisual = brandAsset('login-visual.png')
</script>

<template>
  <section class="login__hero">
    <img class="login__visual" :src="loginVisual" alt="" aria-hidden="true" />

    <div class="login__inner">
      <header class="login__brandbar">
        <BrandMark size="lg" class="login__mark" />
        <div class="login__brandtext">
          <p class="login__brandname">心飞呼叫</p>
          <p class="login__branden">XINFEI CALL CENTER</p>
        </div>
      </header>

      <div class="login__copy">
        <p class="login__eyebrow">智能呼叫中心 · 管理端</p>
        <h1 class="login__headline">
          让每一通电话都有回应，<br />
          也让每一次回应更聪明。
        </h1>

        <ul class="login__points">
          <li>
            <span class="login__index">01</span>
            <div class="login__point">
              <strong>AI 语音应答</strong>
              <span>IVR 可视化编排，流程改完即生效</span>
            </div>
          </li>
          <li>
            <span class="login__index">02</span>
            <div class="login__point">
              <strong>资源统一管理</strong>
              <span>坐席、技能组、线路与号码集中维护</span>
            </div>
          </li>
          <li>
            <span class="login__index">03</span>
            <div class="login__point">
              <strong>全链路留痕</strong>
              <span>通话记录、录音与外呼任务随查随用</span>
            </div>
          </li>
        </ul>
      </div>
    </div>
  </section>
</template>

<style scoped lang="less">
.login__hero {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  padding: var(--xf-gap-3xl);
  overflow: hidden;
  background: var(--xf-overlay-solid);
  color: var(--xf-text-inverse);
}

/* 品牌 + 文案作为一个整体在左栏里垂直居中；内容超出高度时 auto 外边距归零，从顶部继续排，不裁切 */
.login__inner {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--xf-gap-2xl);
  width: 100%;
  margin-block: auto;
}

.login__visual {
  position: absolute;
  right: 0;
  bottom: 0;
  width: auto;
  height: min(42vh, 420px);
  max-height: calc(100vh - 580px);
  opacity: 0.28;
  transform: translateY(10%);
  pointer-events: none;
  user-select: none;
}

.login__brandbar {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: var(--xf-gap-md);
}

.login__mark {
  flex: none;
}

.login__brandtext {
  min-width: 0;
}

.login__brandname {
  font-size: var(--xf-font-2xl);
  font-weight: 600;
  line-height: 1.2;
  letter-spacing: 1px;
}

.login__branden {
  margin-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  letter-spacing: 2px;
  color: var(--xf-text-inverse);
  opacity: 0.46;
}

.login__copy {
  position: relative;
  z-index: 1;
  width: 100%;
  max-width: 560px;
}

.login__eyebrow {
  font-size: var(--xf-font-xs);
  letter-spacing: 2px;
  color: var(--xf-text-inverse);
  opacity: 0.56;
}

.login__headline {
  margin-top: var(--xf-gap-md);
  font-size: var(--xf-font-2xl);
  font-weight: 600;
  line-height: 1.5;
  letter-spacing: 0.5px;
}

.login__points {
  margin-top: var(--xf-gap-2xl);
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-md);
}

.login__points li {
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr);
  gap: var(--xf-gap);
  align-items: start;
}

.login__index {
  padding-top: var(--xf-gap-2xs);
  font-size: var(--xf-font-xs);
  font-variant-numeric: tabular-nums;
  color: var(--xf-text-inverse);
  opacity: 0.36;
}

.login__point {
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap-2xs);
  min-width: 0;

  strong {
    font-size: var(--xf-font);
    font-weight: 600;
  }

  span {
    font-size: var(--xf-font-sm);
    line-height: 1.6;
    color: var(--xf-text-inverse);
    opacity: 0.62;
  }
}

@media (max-width: 1280px) {
  .login__hero {
    padding: var(--xf-gap-2xl);
  }
}

@media (max-width: 960px) {
  .login__hero {
    display: none;
  }
}

@media (min-width: 1600px) {
  .login__hero {
    padding: calc(var(--xf-gap-3xl) + var(--xf-gap-md));
  }

  .login__brandname,
  .login__headline {
    font-size: var(--xf-font-3xl);
  }

  .login__copy {
    max-width: 640px;
  }
}

/* 矮屏收紧上部节奏，先保住标语与三条能力，再谈装饰 */
@media (max-height: 760px) {
  .login__hero {
    padding: var(--xf-gap-2xl);
  }

  .login__inner {
    gap: var(--xf-gap-xl);
  }

  .login__points {
    margin-top: var(--xf-gap-xl);
    gap: var(--xf-gap-xs);
  }
}

@media (max-height: 680px) {
  .login__visual {
    display: none;
  }
}
</style>
