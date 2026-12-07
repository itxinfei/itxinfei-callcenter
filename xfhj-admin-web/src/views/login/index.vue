<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { LockOutlined, UserOutlined } from '@ant-design/icons-vue'
import { login } from '@/apis/auth'
import { brandAsset } from '@/consts/brand'
import BrandMark from '@/components/BrandMark.vue'
import { setToken, setUser } from '@/utils/auth'
import { resetPermissions } from '@/utils/permission'
import { useFieldErrors } from '@/composables/useFieldErrors'

const router = useRouter()
const route = useRoute()
const loading = ref(false)
const loginVisual = brandAsset('login-visual.png')

const form = reactive({
  loginId: '',
  passWord: '',
  tenantCode: ''
})

const { fail: failField, reset: resetFieldErrors, status: fieldStatus, help: fieldHelp } =
  useFieldErrors()

async function onSubmit() {
  resetFieldErrors()
  if (!form.loginId.trim()) {
    failField('loginId', '请输入账号')
    return
  }
  if (!form.passWord) {
    failField('passWord', '请输入密码')
    return
  }
  if (!form.tenantCode.trim()) {
    failField('tenantCode', '请输入租户编码')
    return
  }
  loading.value = true
  try {
    const res = await login({
      loginId: form.loginId.trim(),
      passWord: form.passWord,
      tenantCode: form.tenantCode.trim() || undefined
    })
    setToken(res.data.accessToken)
    setUser({ loginId: form.loginId, tenantCode: form.tenantCode })
    resetPermissions()
    message.success('登录成功')
    const redirect = (route.query.redirect as string) || '/dashboard'
    router.push(redirect)
  } catch (error: unknown) {
    const body = error as { msg?: string; message?: string }
    message.error(body?.msg || body?.message || '登录失败，请检查账号密码或服务是否启动')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login">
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

    <section class="login__panel">
      <div class="login__card">
        <div class="login__mobile-brand">
          <BrandMark class="login__mark" />
          <span>心飞呼叫</span>
        </div>

        <p class="login__kicker">管理端登录</p>
        <h2 class="login__title">欢迎回来</h2>
        <p class="login__subtitle">使用系统账号进入呼叫中心</p>

        <a-form layout="vertical" :model="form" @submit.prevent="onSubmit">
          <a-form-item label="账号" name="loginId" :validate-status="fieldStatus('loginId')" :help="fieldHelp('loginId')">
            <a-input v-model:value="form.loginId" size="large" placeholder="请输入账号" allow-clear>
              <template #prefix><UserOutlined /></template>
            </a-input>
          </a-form-item>

          <a-form-item label="密码" name="passWord" :validate-status="fieldStatus('passWord')" :help="fieldHelp('passWord')">
            <a-input-password
              v-model:value="form.passWord"
              size="large"
              placeholder="请输入密码"
              @press-enter="onSubmit"
            >
              <template #prefix><LockOutlined /></template>
            </a-input-password>
          </a-form-item>

          <a-form-item label="租户编码" name="tenantCode" :validate-status="fieldStatus('tenantCode')" :help="fieldHelp('tenantCode')">
            <a-input
              v-model:value="form.tenantCode"
              size="large"
              placeholder="请输入租户编码，如 000000"
              allow-clear
            />
          </a-form-item>

          <a-button
            type="primary"
            size="large"
            block
            :loading="loading"
            class="login__submit"
            @click="onSubmit"
          >
            登录
          </a-button>
        </a-form>

        <p class="login__meta">账号由管理员统一分配，无法登录请联系系统管理员。</p>
      </div>
    </section>
  </div>
</template>

<style scoped lang="less">
.login {
  display: grid;
  grid-template-columns: 1.12fr 1fr;
  min-height: 100vh;
  min-height: 100dvh;
  background: var(--xf-bg);
}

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

.login__panel {
  display: grid;
  place-items: center;
  padding: var(--xf-gap-3xl);
}

.login__card {
  width: 100%;
  max-width: 420px;
  padding: var(--xf-gap-xl);
  background: var(--xf-surface);
  border: 1px solid var(--xf-border);
  border-radius: var(--xf-radius);
}

.login__mobile-brand {
  display: none;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: var(--xf-gap-lg);

  span {
    font-size: var(--xf-font-lg);
    font-weight: 600;
    color: var(--xf-text-1);
  }
}

.login__kicker {
  font-size: var(--xf-font-xs);
  letter-spacing: 1px;
  color: var(--xf-text-3);
}

.login__title {
  margin-top: var(--xf-gap-xs);
  font-size: var(--xf-font-lg);
  font-weight: 600;
  color: var(--xf-text-1);
}

.login__subtitle {
  margin: var(--xf-gap-xs) 0 var(--xf-gap-lg);
  font-size: var(--xf-font-sm);
  color: var(--xf-text-3);
}

.login__submit {
  margin-top: var(--xf-gap-xs);
  height: 44px;
  border-radius: var(--xf-radius-sm);
}

.login__meta {
  margin-top: var(--xf-gap-lg);
  font-size: var(--xf-font-xs);
  line-height: 1.7;
  color: var(--xf-text-3);
}

@media (max-width: 1280px) {
  .login__hero {
    padding: var(--xf-gap-2xl);
  }

  .login__panel {
    padding: var(--xf-gap-xl);
  }
}

@media (max-width: 960px) {
  .login {
    grid-template-columns: 1fr;
  }

  .login__hero {
    display: none;
  }

  .login__panel {
    padding: var(--xf-gap-xl) var(--xf-gap-lg);
  }

  .login__mobile-brand {
    display: flex;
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

  .login__card {
    max-width: 460px;
    padding: calc(var(--xf-gap-xl) + var(--xf-gap-xs));
  }
}

@media (max-width: 420px) {
  .login__panel {
    padding: var(--xf-gap-lg) var(--xf-gap);
  }

  .login__card {
    padding: var(--xf-gap-lg);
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
