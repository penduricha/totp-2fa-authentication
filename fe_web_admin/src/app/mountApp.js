import { createApp } from 'vue';
import { createRouter, createWebHistory } from 'vue-router';
import { createVuetify } from 'vuetify';
import App from '@/App.vue';

/**
 * Mounts the Vue application with the provided routes and target path.
 * @param {Array} routes The routes to be used in the application.
 * @param {String} targetPath The initial path to navigate to.
 */
export async function mountApp(routes, targetPath) {
    const app = createApp(App);
    const router = createRouter({ history: createWebHistory(), routes });
    app.use(createVuetify());
    app.use(router);

    try {
        await router.replace(targetPath);
    } catch (error) {
        console.error('Error navigating:', error);
    }

    app.mount('#app');
}