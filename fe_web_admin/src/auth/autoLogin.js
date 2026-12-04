import { AdminService } from '@/services/spring/AdminService.js';
import { TokenLogin } from '@/model/TokenLogin.js';

const adminService = new AdminService();
const tokenLogin = new TokenLogin();

/**
 * Attempts to automatically log the user in using stored credentials.
 * @returns {Boolean} True if auto-login is successful, false otherwise.
 */
export async function autoLogin() {
    try {
        return Boolean(await adminService.getDataToAutoLoginAccessToken(tokenLogin));
    } catch (error) {
        console.error('Auto login failed:', error);
        return false;
    }
}