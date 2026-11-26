<template>
  <div class="chat-widget">
    <!-- 悬浮按钮：点击展开聊天窗口 -->
    <button type="button" class="chat-float-btn" :aria-label="t('打开购票助手')" @click="toggleChat" v-if="!visible">
      <el-icon size="24" aria-hidden="true"><ChatDotRound /></el-icon>
      <span class="btn-text">{{ locale === 'en' ? t('助手') : t('购票助手') }}</span>
    </button>

    <!-- 聊天窗口：包含消息列表、航班推荐卡片、输入区域 -->
    <el-card class="chat-window" v-if="visible" shadow="always" :aria-label="t('购票助手')">
      <div class="chat-header">
        <span>{{ t('购票助手') }}</span>
        <el-button text :aria-label="t('关闭购票助手')" @click="visible = false"><el-icon><Close /></el-icon></el-button>
      </div>

      <!-- 消息列表区域：展示用户和 AI 的对话记录 -->
      <div class="chat-body" ref="chatBody">
        <div v-for="(msg, i) in messages" :key="i" :class="['msg', msg.role]">
          <div class="msg-content">{{ msg.role === 'user' ? msg.content : assistantText(msg) }}</div>
          <!-- 航班推荐卡片：当 AI 回复中包含航班数据时渲染 -->
          <div v-if="msg.flights && msg.flights.length > 0" class="flight-recommend">
            <el-card v-for="f in msg.flights" :key="f.id" class="rec-card" shadow="hover"
              @click="goBook(f)">
              <div class="rec-info">
                <strong>{{ f.flightNo }}</strong>
                <span class="rec-airline">{{ place(f.airlineName) }}</span>
              </div>
              <div class="rec-route">
                {{ place(f.departure) }} → {{ place(f.destination) }}
              </div>
              <div class="rec-time">
                {{ f.departureTime }} — {{ f.arrivalTime }}
              </div>
              <div class="rec-bottom">
                <span class="rec-price">¥{{ f.price }}</span>
                <el-tag size="small" :type="f.isDirect === 1 ? 'success' : 'warning'">
                  {{ t(f.isDirect === 1 ? '直飞' : '中转') }}
                </el-tag>
                <span class="rec-seats">{{ t('余{count}座', { count: f.seatsAvailable }) }}</span>
              </div>
            </el-card>
          </div>
        </div>
        <!-- 加载状态提示 -->
        <div v-if="loading" class="msg assistant">
          <em>{{ t('思考中...') }}</em>
        </div>
      </div>

      <!-- 底部输入区域 -->
      <div class="chat-input">
        <el-input v-model="input" :placeholder="t('描述您的出行需求，如：7月1号北京飞上海要直飞...')"
          @keyup.enter="send" :disabled="loading" />
        <el-button type="primary" @click="send" :loading="loading" :disabled="!input.trim()"> 
          {{ t('发送') }}
        </el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { t, place, locale } from '@/i18n'
import { flightCities } from '@/utils/flightCities'
/**
 * ChatWidget - AI 购票助手悬浮聊天组件
 *
 * 功能说明：
 * - 右下角悬浮按钮，点击展开 AI 对话窗口
 * - 用户输入出行需求（自然语言），AI 返回文字回复及航班推荐
 * - 航班推荐以卡片形式展示，点击可跳转到预订页面
 * - 支持回车发送和按钮发送，发送中禁用输入
 * - 自动滚动到最新消息
 */
import { ref, nextTick, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ChatDotRound, Close } from '@element-plus/icons-vue'
import request from '@/utils/request'

const router = useRouter()

// The assistant service uses Chinese city names and preference tokens for its local parser.
function queryForService(input) {
  if (locale.value !== 'en') return input
  let query = input.replace(/xi['’]?an/ig, '西安')
  for (const city of flightCities) {
    query = query.replace(new RegExp(`\\b${place(city)}\\b`, 'gi'), city)
  }
  const terms = { 'day after tomorrow': '后天', tomorrow: '明天', today: '今天',
    weather: '天气', nonstop: '直飞', direct: '直飞', cheapest: '便宜', cheap: '便宜',
    from: '从', to: '到', thanks: '谢谢', help: '帮助' }
  return query.replace(/\b(day after tomorrow|tomorrow|today|weather|nonstop|direct|cheapest|cheap|from|to|thanks|help)\b/gi,
    word => terms[word.toLowerCase()])
}

function assistantText(msg) {
  if (locale.value !== 'en') return msg.content
  if (msg.flights?.length) return t('找到以下航班。')
  if (msg.content?.startsWith('抱歉，未找到 ')) return t('未找到符合条件的航班。')
  const weather = msg.content?.match(/^(.+?)(\d{4})年(\d{2})月(\d{2})日的天气：(.+)$/)
  if (weather) {
    const [, city, year, month, day, report] = weather
    const [condition, ...details] = report.split(' ')
    return t('{city}天气 · {date}：{weather}', {
      city: place(city), date: `${year}-${month}-${day}`, weather: [t(condition), ...details].join(' ')
    })
  }
  return t(msg.content)
}

// 控制聊天窗口的显示与隐藏
const visible = ref(false)
// 用户输入内容
const input = ref('')
// AI 回复加载状态
const loading = ref(false)
// 聊天消息列表容器的 DOM 引用，用于自动滚动
const chatBody = ref(null)
// 消息列表：每项包含 role（user/assistant）、content、可选的 flights 推荐数据
const messages = ref([
  {
    role: 'assistant',
    content: '请描述您的出行需求，例如：明天北京飞上海，优先直飞。'
  }
])

/**
 * 切换聊天窗口的显示/隐藏状态
 */
function toggleChat() {
  visible.value = !visible.value
}

/**
 * 发送消息到 AI 后端
 * - 将用户消息追加到消息列表
 * - 调用 POST /ai/chat 接口获取 AI 回复
 * - 成功后展示 AI 文字回复及航班推荐卡片
 * - 失败时展示错误提示
 * - 发送完成后自动滚动到最新消息
 */
async function send() {
  const msg = input.value.trim()
  if (!msg || loading.value) return

  messages.value.push({ role: 'user', content: msg })
  input.value = ''
  loading.value = true

  try {
    const res = await request.post('/ai/chat', { message: queryForService(msg) })
    messages.value.push({
      role: 'assistant',
      content: res.data.reply,
      flights: res.data.flights
    })
  } catch (e) {
    messages.value.push({
      role: 'assistant',
      content: '购票助手暂时无法回复，请稍后重试。'
    })
  } finally {
    loading.value = false
    scrollToBottom()
  }
}

/**
 * 点击推荐航班卡片后跳转到预订页面
 * @param {Object} flight - 航班信息对象，需包含 id 字段
 */
function goBook(flight) {
  router.push(`/booking/${flight.id}`)
  visible.value = false
}

/**
 * 将聊天消息列表滚动到底部，确保最新消息可见
 * 使用 nextTick 确保 DOM 更新后再执行滚动
 */
function scrollToBottom() {
  nextTick(() => {
    if (chatBody.value) {
      chatBody.value.scrollTop = chatBody.value.scrollHeight
    }
  })
}

// 监听聊天窗口显示状态：窗口打开时自动滚动到底部
watch(visible, (v) => { if (v) scrollToBottom() })
</script>

<style scoped>
.chat-widget {
  position: fixed;
  bottom: 24px;
  right: 24px;
  z-index: 999;
}
.chat-float-btn {
  width: 60px;
  height: 60px;
  padding: 0;
  border-radius: 50%;
  border: 0;
  background: #182435;
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  font: inherit;
}
.chat-float-btn:hover { background: #28405c; }
.btn-text {
  font-size: 11px;
}
.chat-window {
  width: min(420px, calc(100vw - 48px));
  height: min(560px, calc(100dvh - 48px));
}
.chat-window :deep(.el-card__body) {
  height: 100%;
  display: flex;
  flex-direction: column;
}
.chat-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: bold;
  font-size: 16px;
  padding-bottom: 8px;
  border-bottom: 1px solid #ebeef5;
}
.chat-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 12px 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.msg {
  max-width: 85%;
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 14px;
  line-height: 1.6;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
.msg.user {
  align-self: flex-end;
  background: #1d5fbf;
  color: #fff;
}
.msg.assistant {
  align-self: flex-start;
  background: #f4f4f5;
  color: #303133;
}
.flight-recommend {
  margin-top: 8px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.rec-card {
  cursor: pointer;
  padding: 10px;
}
.rec-card:hover {
  border-color: #409eff;
}
.rec-info strong {
  font-size: 15px;
  margin-right: 8px;
}
.rec-airline {
  color: #909399;
  font-size: 12px;
}
.rec-route {
  font-weight: bold;
  margin: 4px 0;
}
.rec-time {
  font-size: 12px;
  color: #606266;
}
.rec-bottom {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 4px;
}
.rec-price {
  font-size: 20px;
  font-weight: bold;
  color: #f56c6c;
}
.rec-seats {
  font-size: 12px;
  color: #909399;
}
.chat-input {
  display: flex;
  gap: 8px;
  padding-top: 8px;
  border-top: 1px solid #ebeef5;
}

@media (max-width: 600px) {
  .chat-widget { bottom: 12px; right: 12px; }
  .chat-float-btn { width: 52px; height: 52px; }
  .chat-window { width: min(420px, calc(100vw - 24px)); height: min(560px, calc(100dvh - 24px)); }
  .chat-window :deep(.el-card__body) { padding: 12px; }
  .chat-header :deep(.el-button), .chat-input :deep(.el-button) { min-height: 44px; }
}
</style>
