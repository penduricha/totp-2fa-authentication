/**
 * Quản lý trạng thái khóa form đăng nhập khi nhập sai nhiều lần.
 */
export class LoginLockManager {
    static LOCK_STORAGE_KEY = 'login.totpLock';
    static DEFAULT_SECONDS = 300;

    constructor(onTick, onRelease) {
        this.onTick = onTick;
        this.onRelease = onRelease;
        this.timer = null;
        this.until = 0;
    }

    start(seconds) {
        const total = Math.max(1, Math.ceil(Number(seconds) || LoginLockManager.DEFAULT_SECONDS));
        this.until = Date.now() + total * 1000;
        this.persist(total);
        this.runTimer();
    }

    runTimer() {
        this.stop();
        this.timer = setInterval(() => {
            const remaining = Math.ceil((this.until - Date.now()) / 1000);
            if (remaining <= 0) {
                this.release();
            } else if (this.onTick) {
                this.onTick(remaining);
            }
        }, 1000);
    }

    stop() {
        if (this.timer) {
            clearInterval(this.timer);
            this.timer = null;
        }
    }

    release() {
        this.stop();
        this.until = 0;
        localStorage.removeItem(LoginLockManager.LOCK_STORAGE_KEY);
        if (this.onRelease) this.onRelease();
    }

    persist(seconds) {
        try {
            localStorage.setItem(LoginLockManager.LOCK_STORAGE_KEY, JSON.stringify({
                until: this.until,
            }));
        } catch (e) {
            // silent
        }
    }

    restore() {
        try {
            const raw = localStorage.getItem(LoginLockManager.LOCK_STORAGE_KEY);
            if (!raw) return null;
            const saved = JSON.parse(raw);
            const remaining = Math.ceil((saved.until - Date.now()) / 1000);
            if (remaining > 0) {
                this.until = saved.until;
                this.runTimer();
                return remaining;
            }
            this.release();
        } catch (e) {
            this.release();
        }
        return null;
    }
}
