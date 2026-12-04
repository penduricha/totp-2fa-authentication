import { onRemoteLogout } from '@/assets/auth-sync.js';
import { clearSessionAndGoToLogin } from './clearSessionAndGoToLogin.js';

/**
 * Sets up cross-tab logout functionality to handle remote logout events.
 */
export function setupCrossTabLogout() {
    onRemoteLogout(clearSessionAndGoToLogin);
}