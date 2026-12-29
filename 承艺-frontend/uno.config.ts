import { defineConfig, presetUno } from 'unocss'

// UnoCSS 配置：颜色与设计稿保持一致，只沉淀高频卡片与按钮快捷类
export default defineConfig({
  presets: [presetUno()],
  theme: {
    colors: {
      paper: '#F6F3EC',
      card: '#FCFAF5',
      ink: '#26221C',
      dai: '#3F5560',
      'dai-soft': '#6E7E87',
      cinnabar: '#A64B3C',
      line: '#DDD4C4',
    },
  },
  shortcuts: {
    'cy-card': 'bg-card border border-line rounded-sm',
    'cy-btn': 'inline-flex items-center justify-center h-10 px-5 border border-dai text-dai text-sm cursor-pointer transition-colors hover:bg-dai hover:text-card',
    'cy-btn-solid': 'inline-flex items-center justify-center h-10 px-5 bg-dai border border-dai text-card text-sm cursor-pointer transition-opacity hover:opacity-90',
    'cy-title': 'font-serif text-ink tracking-wide',
  },
})
