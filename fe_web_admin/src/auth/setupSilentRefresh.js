import { silentRefresher } from '@/services/auth/SilentTokenRefresher.js';
import { AdminService } from '@/services/spring/AdminService.js';
import { TokenLogin } from '@/model/TokenLogin.js';
import { clearSessionAndGoToLogin } from './clearSessionAndGoToLogin.js';

const adminService = new AdminService();
const tokenLogin = new TokenLogin();

/**
 * Initializes silent token refresh to maintain user sessions without interruption.
 */
export function setupSilentRefresh() {
    silentRefresher.init({
        tokenLogin,
        adminService,
        onSessionExpired: clearSessionAndGoToLogin,
    });
}