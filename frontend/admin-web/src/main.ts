import { createPinia } from 'pinia'
import { createApp } from 'vue'
import { useSessionStore } from '@shared/auth/session'
import App from './App.vue'
import { router } from './router'
import './styles/main.css'

const app = createApp(App)
app.use(createPinia())

useSessionStore().init('admin', () => {
  const current = router.currentRoute.value
  if (!current.meta.public) router.push({ path: '/admin/login', query: { redirect: current.fullPath } })
})

app.use(router)
app.mount('#app')
