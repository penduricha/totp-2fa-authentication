import { silentRefresher } from '@/services/auth/SilentTokenRefresher.js';
import { clearSessionAndGoToLogin } from './auth/clearSessionAndGoToLogin.js';
import { setupCrossTabLogout } from './auth/setupCrossTabLogout.js';
import { setupSilentRefresh } from './auth/setupSilentRefresh.js';
import { autoLogin } from './auth/autoLogin.js';
import { mountApp } from './app/mountApp.js';
import { resolveTargetPath } from './router/resolveTargetPath.js';
import RouterMgmt from '@/router/RouterMgmt.js';
import routersBeforeLogin from '@/router/routers_before_login.js';
import routersAfterLogin from '@/router/routers_after_login.js';

const LOGIN_PATH = '/login';
const NOT_FOUND_PATH = '/404-not-found';
const routerManagement = new RouterMgmt();

/**
 * Initializes the application by setting up authentication, routing, and mounting the Vue app.
 */
export async function bootstrap() {
    setupCrossTabLogout();
    setupSilentRefresh();

    const isLoggedIn = await autoLogin();
    if (import.meta.env.DEV) console.log('Status login auto:', isLoggedIn);
    if (!isLoggedIn) {
        routerManagement.removePathFromLocalStorage();
        clearSessionAndGoToLogin();
    }

    const routes = isLoggedIn ? routersAfterLogin : routersBeforeLogin;
    const targetPath = resolveTargetPath(window.location.pathname, routes, isLoggedIn);
    if (isLoggedIn) silentRefresher.start();

    await mountApp(routes, targetPath);
}
