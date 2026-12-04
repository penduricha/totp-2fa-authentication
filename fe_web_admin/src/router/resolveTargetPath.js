import RouterMgmt from '@/router/RouterMgmt.js';

const LOGIN_PATH = '/login';
const NOT_FOUND_PATH = '/404-not-found';
const routerManagement = new RouterMgmt();

/**
 * Resolves the target path based on the current path, login status, and available routes.
 * @param {String} currentPath The current URL path.
 * @param {Array} routes The available routes.
 * @param {Boolean} isLoggedIn Whether the user is logged in.
 * @returns {String} The resolved target path.
 */
export function resolveTargetPath(currentPath, routes, isLoggedIn) {
    const matchedRoute = routes.find((route) => route.path === currentPath);
    if (!isLoggedIn) {
        if (!matchedRoute || matchedRoute.allow === false) return LOGIN_PATH;
    } else if (!matchedRoute) {
        return NOT_FOUND_PATH;
    }

    if (currentPath === '/') {
        if (!isLoggedIn) return LOGIN_PATH;
        return routerManagement.getPathFromLocalStorage() || routes[0]?.path || NOT_FOUND_PATH;
    }

    const pathSession = routerManagement.getPathFromSessionStorage();
    const canRestoreSession = pathSession && pathSession !== currentPath
        && routes.some((route) => route.path === pathSession);
    return canRestoreSession ? pathSession : currentPath;
}