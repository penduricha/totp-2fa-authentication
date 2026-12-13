<script>
import './modal-activate-2fa.scss';
// npm install @phosphor-icons/vue --legacy-peer-deps
import { PhCopy, PhCheck, PhCheckCircle, PhWarningCircle, PhKey, PhShieldCheck, PhClock, PhArrowClockwise } from '@phosphor-icons/vue'
import { TokenLogin } from '@/model/TokenLogin.js'
import { EnrollmentRepository } from '@/repository/EnrollmentRepository.js'

const FEEDBACK_DURATION = 3000 // ms: thời gian hiện alert + icon tích

export default {
  name: "ModalActivate2FA",

  // activated   : đã ghi xong, đang CHỜ mobile xác nhận -> CardSettingTwoFA chuyển sang khung vàng
  // busy-change : true khi bắt đầu gọi API "Kích hoạt", false khi xong -> khóa / mở tương tác cả trang
  emits: ['activated', 'busy-change'],

  components: {
    PhCopy,
    PhCheck,
    PhCheckCircle,
    PhWarningCircle,
    PhKey,
    PhShieldCheck,
    PhClock,
    PhArrowClockwise
  },

  data() {
    return {
      copied: false, // true => nút đổi sang icon tích trắng (nền --blue-color)
      alert: { show: false, type: 'success', message: '' },
      feedbackTimer: null,

      // Khóa Base32 do Spring Boot sinh (lưu ở Redis: EnrollSession). Rỗng = chưa có khóa.
      secretKey: '',
      loadingSecretKey: false,
      secretKeyError: '',
      intervalSeconds: 30, // khớp ô chọn "Tần suất đổi mã" (15 | 30 | 45 | 60)

      //btn activate
      textButtonActivate: 'Kích hoạt',
      disableButtonActivate: false,
      loadingButtonActivate: false,
    }
  },

  // ================= LIFECYCLE =================

  // created: chưa có DOM. Tạo các đối tượng dùng chung. Các biến dưới đây KHÔNG đặt trong data()
  // vì chỉ là cờ nội bộ / đối tượng gọi API, không cần Vue theo dõi để vẽ lại giao diện.
  created() {
    this.enrollmentRepository = new EnrollmentRepository()
    this.tokenLogin = new TokenLogin() // tạo giống cách bạn đang tạo ở nơi khác
    this.isModalOpen = false
    this.startRequestId = 0 // đánh số mỗi lần xin khóa để bỏ kết quả của lần đã cũ
  },

  // mounted: DOM đã có. Lắng nghe sự kiện của Bootstrap Modal (bắn trên chính phần tử modal):
  //  - show.bs.modal : modal BẮT ĐẦU mở (nút "Kích hoạt 2FA" ở InformationPage bấm vào)
  //  - hide.bs.modal : modal BẮT ĐẦU đóng, dù đóng bằng nút X, bấm ra ngoài hay phím Esc
  //  - pagehide      : tắt tab / đóng trình duyệt
  mounted() {
    this.modalElement = this.$el
    this.modalElement.addEventListener('show.bs.modal', this.handleModalShow)
    this.modalElement.addEventListener('hide.bs.modal', this.handleModalHide)
    window.addEventListener('pagehide', this.handlePageHide)
  },

  // beforeUnmount: chuyển sang trang khác trong app (component bị gỡ) -> dọn listener
  // và xóa khóa nếu modal đang mở.
  beforeUnmount() {
    clearTimeout(this.feedbackTimer)

    this.modalElement?.removeEventListener('show.bs.modal', this.handleModalShow)
    this.modalElement?.removeEventListener('hide.bs.modal', this.handleModalHide)
    window.removeEventListener('pagehide', this.handlePageHide)

    this.releaseSecretKey()
  },

  methods: {
    // ===== Khóa bí mật: xin khi mở modal, xóa khi đóng / rời đi =====

    handleModalShow() {
      this.isModalOpen = true
      this.requestSecretKey()
    },

    // Bootstrap cho phép HỦY việc đóng bằng preventDefault().
    // Đang gọi API "Kích hoạt" thì KHÔNG cho đóng (nút X, bấm ra ngoài, Esc): nếu đóng giữa chừng,
    // handler bên dưới sẽ xóa khóa ở Redis và lệnh kích hoạt đang bay sẽ thất bại (410).
    handleModalHide(event) {
      if (this.loadingButtonActivate) {
        event.preventDefault()
        return
      }
      this.releaseSecretKey()
    },

    // Tắt tab: yêu cầu fetch keepalive vẫn được gửi dù trang đang đóng
    handlePageHide() {
      if (!this.isModalOpen) return
      this.isModalOpen = false
      this.enrollmentRepository.cancelEnrollmentOnPageHide(this.tokenLogin)
    },

    // Gọi Spring Boot sinh khóa Base32 mới (cũng dùng cho nút "Thử lại")
    async requestSecretKey() {
      const requestId = ++this.startRequestId
      this.secretKey = ''
      this.secretKeyError = ''
      this.loadingSecretKey = true

      const result = await this.enrollmentRepository
          .startEnrollment(this.tokenLogin, this.intervalSeconds)

      // Lần xin này đã cũ (modal đã đóng hoặc mở lại trong lúc chờ API): bỏ kết quả.
      // Nếu server vừa tạo khóa mà modal đã đóng thì xóa ngay, không để khóa mồ côi trên Redis.
      if (requestId !== this.startRequestId) {
        if (result.success && !this.isModalOpen) {
          await this.enrollmentRepository.cancelEnrollment(this.tokenLogin)
        }
        return
      }

      this.loadingSecretKey = false

      if (!result.success) {
        this.secretKeyError = result.message
        this.showFeedback(false, result.message)
        return
      }
      this.secretKey = result.data.secretKey
    },

    // Modal đóng (mọi cách) hoặc component bị gỡ: xóa khóa trong bộ nhớ trình duyệt
    // và báo Spring Boot xóa khóa trên Redis. Không chờ kết quả (có TTL 5 phút dự phòng).
    releaseSecretKey() {
      const wasOpen = this.isModalOpen
      this.isModalOpen = false
      this.startRequestId++ // vô hiệu hóa lần xin khóa đang chờ (nếu có)

      this.secretKey = ''
      this.secretKeyError = ''
      this.loadingSecretKey = false

      if (wasOpen) {
        this.enrollmentRepository.cancelEnrollment(this.tokenLogin)
      }
    },

    async copySecret() {
      const input = this.$refs.secretInput
      const text = input.value
      if (!text) return // chưa có khóa thì không có gì để sao chép

      // try {
      //   if (navigator.clipboard && window.isSecureContext) {
      //     // Cách hiện đại (cần HTTPS hoặc localhost)
      //     await navigator.clipboard.writeText(text)
      //   } else {
      //     // Dự phòng cho HTTP / trình duyệt cũ: chọn chính ô input rồi copy.
      //     // Không tạo <textarea> ngoài modal vì focus trap của Bootstrap sẽ chặn focus.
      //     input.focus()
      //     input.select()
      //     input.setSelectionRange(0, text.length) // iOS Safari
      //     if (!document.execCommand('copy')) throw new Error('execCommand copy failed')
      //   }
      //   this.showFeedback(true, 'Đã sao chép khóa bí mật!')
      // } catch (error) {
      //   console.error('Copy secret key failed:', error)
      //   this.showFeedback(false, 'Không thể sao chép, vui lòng sao chép thủ công.')
      // }
      try {
        if (!navigator.clipboard) throw new Error('Clipboard API unavailable')
        await navigator.clipboard.writeText(text)
        this.showFeedback(true, 'Đã sao chép khóa bí mật!')
      } catch (error) {
        console.error('Copy secret key failed:', error)
        this.showFeedback(false, 'Không thể sao chép, vui lòng sao chép thủ công.')
      }
    },

    // Bật trạng thái loading cho nút Kích hoạt:
    // khóa nút, ẩn chữ (template sẽ hiện spinner thay cho chữ)
    loadButtonActivate() {
      this.loadingButtonActivate = true
      this.disableButtonActivate = true
      this.textButtonActivate = ''
      this.$emit('busy-change', true) // khóa tương tác cả trang
    },

    // Tắt trạng thái loading, khôi phục chữ "Kích hoạt"
    stopLoadButtonActivate() {
      this.loadingButtonActivate = false
      this.disableButtonActivate = false
      this.textButtonActivate = 'Kích hoạt'
      this.$emit('busy-change', false) // mở lại tương tác, dù thành công hay lỗi
    },

    // Bấm "Kích hoạt": ghi khóa xuống MariaDB ở trạng thái CHỜ XÁC NHẬN.
    // Gửi lên server: chu kỳ đang chọn (15/30/45/60). adminId lấy từ token; khóa bí mật server đã giữ
    // ở Redis từ lúc mở modal nên KHÔNG gửi lại khóa qua mạng lần nữa.
    // 2FA CHƯA bật thật: chỉ bật khi app Authenticator trên điện thoại gửi đúng mã 6 số đầu tiên.
    async handleActivate2FAEvent() {
      if (this.loadingButtonActivate || !this.secretKey) return // chặn bấm liên tục / chưa có khóa

      this.loadButtonActivate()
      let activated = false
      try {
        const result = await this.enrollmentRepository
            .activateEnrollment(this.tokenLogin, this.intervalSeconds)

        if (!result.success) {
          this.showFeedback(false, result.message)
          // Khóa chờ ở Redis đã hết hạn (5 phút): xin khóa mới để admin thử lại
          if (result.expired) await this.requestSecretKey()
          return
        }

        // Thành công: khóa đã nằm ở MariaDB (đã mã hóa), Redis đã bị server xóa.
        // Hạ cờ isModalOpen để lúc đóng modal không gọi DELETE thừa; xóa khóa khỏi bộ nhớ trang.
        this.isModalOpen = false
        this.startRequestId++
        this.secretKey = ''
        activated = true

        this.$emit('activated', {
          expiresInSeconds: result.data.expiresInSeconds,
          periodSeconds: result.data.periodSeconds,
        })
      } catch (error) {
        console.error('Activate 2FA failed:', error)
        this.showFeedback(false, 'Không thể kích hoạt. Vui lòng thử lại.')
      } finally {
        this.stopLoadButtonActivate() // luôn mở lại tương tác dù thành công hay lỗi
      }

      // Xong thì đóng modal: thẻ 2FA phía sau đã chuyển sang "Đang chờ xác nhận" và tự cập nhật bằng polling.
      // Bấm đúng nút X (data-bs-dismiss) để Bootstrap tự đóng; phải chờ DOM bỏ `disabled` của nút đó.
      if (activated) {
        await this.$nextTick()
        this.$refs.btnClose?.click()
      }
    },

    // Hiện alert + (nếu thành công) đổi icon, rồi tự khôi phục sau FEEDBACK_DURATION.
    // Bấm liên tục sẽ reset lại bộ đếm 3 giây.
    showFeedback(success, message) {
      clearTimeout(this.feedbackTimer)
      this.copied = success
      this.alert = { show: true, type: success ? 'success' : 'danger', message }

      this.feedbackTimer = setTimeout(() => {
        this.copied = false
        this.alert.show = false // giữ nguyên message để hiệu ứng mờ dần không bị mất chữ
      }, FEEDBACK_DURATION)
    }
  }
}
</script>

<template>
  <div class="modal fade modal-2fa" id="setup2FaModal" tabindex="-1" aria-labelledby="setup2FaModalLabel" aria-hidden="true">
    <!-- modal-dialog-scrollable: màn hình thấp (xoay ngang) thì body cuộn, header/footer cố định -->
    <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable">
      <!-- Đang gọi API Kích hoạt: inert = chặn cả chuột lẫn bàn phím trong modal -->
      <div class="modal-content shadow-lg border-0 google-modal-card"
           :inert="loadingButtonActivate ? '' : null"
           :aria-busy="loadingButtonActivate">
        <!-- Header Modal -->
        <div class="modal-header google-modal-header">
          <div class="google-modal-header__icon">
            <PhKey :size="24" weight="bold" />
          </div>
          <div class="google-modal-header__text">
            <h5 class="modal-title" id="setup2FaModalLabel">
              Thiết lập Xác thực 2 bước (2FA)
            </h5>
            <p class="modal-subtitle">Thêm lớp bảo mật bằng ứng dụng Authenticator</p>
          </div>
          <button ref="btnClose" type="button" class="btn-close" data-bs-dismiss="modal"
                  aria-label="Đóng" :disabled="loadingButtonActivate"/>
        </div>

        <!-- Khóa bí mật (không có mã dự phòng: quên khóa thì hủy và cài lại) -->
        <div class="modal-body google-modal-body">
          <!-- Đã bỏ class "small": cỡ chữ do biến --m2fa-text-size trong SCSS điều khiển theo thiết bị -->
          <p class="modal-2fa__desc text-secondary">
            Sao chép chuỗi khóa bí mật dưới đây và dán vào ứng dụng di động <strong>Authenticator</strong> của bạn để bắt đầu sinh mã 6 số.
            Khóa chỉ hiển thị trong cửa sổ này; nếu quên, hãy hủy và cài lại.
          </p>

          <!-- Khóa Bí Mật (Secret Key) -->
          <div class="modal-2fa__field">
            <label for="secretKey2fa" class="form-label google-field-label">
              <PhShieldCheck :size="16" weight="bold" />
              <span>KHÓA BÍ MẬT (SECRET KEY):</span>
            </label>
            <div class="input-group google-secret-group">
              <input
                  id="secretKey2fa"
                  ref="secretInput"
                  type="text"
                  class="form-control modal-2fa__secret font-monospace google-secret-input"
                  :value="secretKey"
                  :placeholder="loadingSecretKey ? 'Đang tạo khóa bí mật...' : (secretKeyError ? 'Không thể tạo khóa' : '')"
                  :aria-busy="loadingSecretKey"
                  readonly
                  autocomplete="off"
                  spellcheck="false"
                  @focus="$event.target.select()"
              >
              <!-- Khi đã copy: dùng style Google primary/copied -->
              <button
                  class="btn btn-copy google-copy-btn"
                  :class="copied ? 'is-copied' : ''"
                  type="button"
                  :disabled="!secretKey"
                  :aria-label="copied ? 'Đã sao chép' : 'Sao chép khóa bí mật'"
                  :title="copied ? 'Đã sao chép' : 'Sao chép'"
                  @click="copySecret"
              >
                <PhCheck v-if="copied" :size="20" weight="bold" aria-hidden="true" />
                <PhCopy v-else :size="20" weight="bold" aria-hidden="true" />
                <span class="btn-copy__text">{{ copied ? 'Đã chép' : 'Sao chép' }}</span>
              </button>
            </div>
            <!-- Lỗi tạo khóa (mất mạng, hết phiên...): cho thử lại ngay trong modal -->
            <button
                v-if="secretKeyError"
                type="button"
                class="btn btn-link p-0 mt-2 small text-danger d-inline-flex align-items-center gap-1"
                @click="requestSecretKey"
            >
              <PhArrowClockwise :size="16" weight="bold" />
              <span>Thử tạo lại khóa</span>
            </button>
          </div>

          <!-- Tùy chọn tần suất thời gian (Time Interval) -->
          <div class="modal-2fa__field">
            <label for="interval2fa" class="form-label google-field-label">
              <PhClock :size="16" weight="bold" />
              <span>TẦN SUẤT ĐỔI MÃ (INTERVAL):</span>
            </label>
            <select id="interval2fa" v-model.number="intervalSeconds" class="form-select google-select" aria-describedby="interval2faHelp">
              <option value="15">15 giây (Nâng cao)</option>
              <option value="30">30 giây (Chuẩn Google Auth)</option>
              <option value="45">45 giây</option>
              <option value="60">60 giây (Mở rộng)</option>
            </select>
            <div id="interval2faHelp" class="form-text google-hint-text">Lựa chọn thời gian đếm ngược đổi mã OTP trên ứng dụng Authenticator di động.</div>
          </div>
        </div>

        <!-- Footer Modal: Google pill action buttons -->
        <div class="modal-footer google-modal-footer">
          <button
              type="button"
              class="btn-activate google-btn-activate"
              :class="{ 'is-loading': loadingButtonActivate }"
              :disabled="disableButtonActivate || !secretKey"
              :aria-busy="loadingButtonActivate"
              :aria-label="loadingButtonActivate ? 'Đang xử lý' : null"
              @click="handleActivate2FAEvent"
          >
            <span v-if="loadingButtonActivate" class="btn-activate__spinner" aria-hidden="true"></span>
            <span v-if="textButtonActivate">{{ textButtonActivate }}</span>
          </button>
        </div>
      </div>
    </div>

    <!-- Alert thông báo sao chép -->
    <Teleport to="body">
      <div class="copy-alert-container" aria-live="polite" aria-atomic="true">
        <Transition name="copy-alert">
          <div
              v-if="alert.show"
              class="copy-alert alert"
              :class="alert.type === 'success' ? 'copy-alert--success' : 'alert-danger'"
          >
            <PhCheckCircle v-if="alert.type === 'success'" :size="20" weight="fill" aria-hidden="true" />
            <PhWarningCircle v-else :size="20" weight="fill" aria-hidden="true" />
            <span>{{ alert.message }}</span>
          </div>
        </Transition>
      </div>
    </Teleport>
  </div>
</template>