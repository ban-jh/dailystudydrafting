import { createPinia } from 'pinia'
import { createApp } from 'vue'
import { useSessionStore } from '@shared/auth/session'
import { useAppStore } from '@shared/stores/app'
import App from './App.vue'
import { router } from './router'
import './styles/main.css'

const app = createApp(App)
app.use(createPinia())

useSessionStore().init('user', () => {
  // 토큰 재발급 실패 → 로그인 화면으로, 로그인 후 원래 경로로 복귀 (11_화면컨텐츠 공통 상태 처리)
  const current = router.currentRoute.value
  if (!current.meta.public) router.push({ path: '/login', query: { redirect: current.fullPath } })
}, () => useAppStore().enterMaintenance())

app.use(router)
app.mount('#app')
