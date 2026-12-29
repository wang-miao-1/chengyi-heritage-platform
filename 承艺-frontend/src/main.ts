import { createApp } from 'vue'
import { createPinia } from 'pinia'
import 'uno.css'
import '@/styles/tokens.css'
import '@/styles/global.css'
import App from './App.vue'
import router from './router'
import { vReveal } from './directives/reveal'

// 应用入口：装配 Pinia、路由与全局指令，再挂载到 #app
const app = createApp(App)
app.use(createPinia())
app.use(router)
app.directive('reveal', vReveal)
app.mount('#app')
