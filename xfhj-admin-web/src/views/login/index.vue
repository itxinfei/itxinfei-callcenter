<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { LockOutlined, UserOutlined } from '@ant-design/icons-vue'
import { login } from '@/apis/auth'
import { brandAsset } from '@/consts/brand'
import { setToken, setUser } from '@/utils/auth'
import { resetPermissions } from '@/utils/permission'

const router = useRouter()
const route = useRoute()
const loading = ref(false)
const logoMark = brandAsset('logo-mark-white.png')
const loginVisual = brandAsset('login-visual.png')

const form = reactive({
  loginId: '',
  passWord: '',
  tenantCode: ''
})

async function onSubmit() {
  if (!form.loginId || !form.passWord) {
    message.warning('请输入账号和密码')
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
      <div class="login__hero-inner">
        <div class="login__mark">
          <img :src="logoMark" alt="心飞呼叫" />
        </div>
        <h1 class="login__brand">心飞呼叫</h1>
        <p class="login__slogan">让每一通电话都有回应，也让每一次回应更聪明。</p>
        <ul class="login__points">
          <li>AI 语音应答 + IVR 可视化编排</li>
          <li>坐席、技能组、线路与号码统一管理</li>
          <li>通话记录、录音与外呼任务全链路留痕</li>
        </ul>
      </div>
    </section>

    <section class="login__panel">
      <div class="login__form-wrap">
        <div class="login__mobile-brand">
          <div class="login__mark"><img :src="logoMark" alt="心飞呼叫" /></div>
          <span>心飞呼叫</span>
        </div>
        <h2 class="login__title">登录</h2>
        <p class="login__subtitle">使用系统账号进入管理端</p>

        <a-form layout="vertical" :model="form" @submit.prevent="onSubmit">
          <a-form-item label="账号" name="loginId">
            <a-input v-model:value="form.loginId" size="large" placeholder="请输入账号" allow-clear>
              <template #prefix><UserOutlined /></template>
            </a-input>
          </a-form-item>

          <a-form-item label="密码" name="passWord">
            <a-input-password
              v-model:value="form.passWord"
              size="large"
              placeholder="请输入密码"
              @press-enter="onSubmit"
            >
              <template #prefix><LockOutlined /></template>
            </a-input-password>
          </a-form-item>

          <a-form-item label="租户编码" name="tenantCode">
            <a-input
              v-model:value="form.tenantCode"
              size="large"
              placeholder="单租户部署可留空"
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

        <p class="login__tip">首次使用请先在服务端导入 sql 并确认 xfhj-boot 已启动。</p>
      </div>
    </section>
  </div>
</template>

<style scoped lang="less">
.login {
  display: grid;
  grid-template-columns: 1.1fr 1fr;
  min-height: 100vh;
  background: var(--xf-bg);
}

.login__hero {
  position: relative;
  display: flex;
  align-items: center;
  padding: 64px;
  overflow: hidden;
  background: var(--xf-overlay-solid);
  color: var(--xf-text-inverse);
}

.login__visual {
  position: absolute;
  right: -60px;
  bottom: -100px;
  width: min(46vw, 460px);
  opacity: 0.5;
  pointer-events: none;
  user-select: none;
}

.login__hero-inner {
  position: relative;
  z-index: 1;
  max-width: 460px;
}

.login__mark {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  border-radius: var(--xf-radius);
  background: var(--xf-primary);
  box-shadow: var(--xf-shadow-primary);

  img {
    width: 30px;
    height: 30px;
    object-fit: contain;
  }
}

.login__brand {
  margin-top: 20px;
  font-size: 34px;
  letter-spacing: 1px;
}

.login__slogan {
  margin-top: 12px;
  font-size: 14px;
  line-height: 1.8;
  color: rgba(255, 255, 255, 0.72);
}

.login__points {
  margin-top: 36px;
  display: flex;
  flex-direction: column;
  gap: var(--xf-gap);

  li {
    padding-left: 18px;
    font-size: 13px;
    color: rgba(255, 255, 255, 0.66);
    position: relative;

    &::before {
      content: '';
      position: absolute;
      left: 0;
      top: 7px;
      width: 6px;
      height: 6px;
      border-radius: 50%;
      background: rgba(106, 164, 255, 0.9);
    }
  }
}

.login__panel {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;
}

.login__form-wrap {
  width: 100%;
  max-width: 380px;
}

.login__mobile-brand {
  display: none;
  align-items: center;
  gap: var(--xf-gap);
  margin-bottom: 28px;

  .login__mark {
    width: 40px;
    height: 40px;
    box-shadow: none;

    img {
      width: 28px;
      height: 28px;
    }
  }

  span {
    font-size: 18px;
    font-weight: 600;
    color: var(--xf-text-1);
  }
}

.login__title {
  font-size: 24px;
  color: var(--xf-text-1);
}

.login__subtitle {
  margin: 6px 0 28px;
  font-size: 13px;
  color: var(--xf-text-3);
}

.login__submit {
  margin-top: 8px;
  height: 44px;
  border-radius: var(--xf-radius-sm);
}

.login__tip {
  margin-top: 20px;
  font-size: 12px;
  color: var(--xf-text-3);
  line-height: 1.7;
}

@media (max-width: 960px) {
  .login {
    grid-template-columns: 1fr;
  }

  .login__hero {
    display: none;
  }

  .login__panel {
    padding: 32px 24px;
  }

  .login__mobile-brand {
    display: flex;
  }
}

/* 矮屏缩小插画并压到右下角，避免挤压文案 */
@media (max-height: 820px) {
  .login__visual {
    width: min(34vw, 320px);
    right: -40px;
    bottom: -50px;
    opacity: 0.42;
  }
}

@media (max-height: 700px) {
  .login__visual {
    display: none;
  }
}
</style>
