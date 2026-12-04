import { silentRefresher } from '@/services/auth/SilentTokenRefresher.js';
import { TokenLogin } from '@/model/TokenLogin.js';
import RouterMgmt from '@/router/RouterMgmt.js';

const LOGIN_PATH = '/login';
const tokenLogin = new TokenLogin();
const routerManagement = new RouterMgmt();

/**
 * Clears the user session and redirects to the login page.
 */
export function clearSessionAndGoToLogin() {
    console.log('Session expired, redirecting to login...');
    silentRefresher.stop();
    tokenLogin.removeAccessTokenAndRefreshTokenFromStorage();
    if (window.location.pathname === LOGIN_PATH) return;

    try {
        routerManagement.removePathFromLocalStorage();
        sessionStorage.clear();
    } catch (error) {
        console.error('Error clearing session:', error);
    }

    window.location.replace(LOGIN_PATH);
}