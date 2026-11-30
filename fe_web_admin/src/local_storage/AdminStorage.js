/**
 * Quản lý các thông tin admin cần lưu ở trình duyệt.
 * Access token/Refresh token KHÔNG lưu ở đây (xem TokenLogin.js).
 */
export default class AdminStorage {
    static STORAGE_KEYS = {
        ADMIN_ID: 'login.adminId',
        REMEMBER_ME_ADMIN_ID: 'login.rememberMe.adminId',
    };

    // --- Admin ID hiện tại (dùng cho các API cần adminId làm tham số) ---

    setAdminIdToLocalStorage(adminId) {
        try {
            localStorage.setItem(AdminStorage.STORAGE_KEYS.ADMIN_ID, adminId);
        } catch (e) {
            // silent
        }
    }

    getAdminIdToLocalStorage() {
        try {
            return localStorage.getItem(AdminStorage.STORAGE_KEYS.ADMIN_ID);
        } catch (e) {
            return null;
        }
    }

    removeAdminIdFromLocalStorage() {
        try {
            localStorage.removeItem(AdminStorage.STORAGE_KEYS.ADMIN_ID);
        } catch (e) {
            // silent
        }
    }

    // --- Ghi nhớ mã quản trị viên (checkbox "Ghi nhớ") ---

    static saveRememberMe(adminId) {
        try {
            localStorage.setItem(AdminStorage.STORAGE_KEYS.REMEMBER_ME_ADMIN_ID, adminId);
        } catch (e) {
            // silent
        }
    }

    static getRememberMe() {
        try {
            return localStorage.getItem(AdminStorage.STORAGE_KEYS.REMEMBER_ME_ADMIN_ID);
        } catch (e) {
            return null;
        }
    }

    static removeRememberMe() {
        try {
            localStorage.removeItem(AdminStorage.STORAGE_KEYS.REMEMBER_ME_ADMIN_ID);
        } catch (e) {
            // silent
        }
    }
}

