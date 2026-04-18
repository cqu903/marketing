import { defineConfig } from '@umijs/max';
import defaultSettings from './defaultSettings';
import proxy from './proxy';
import routes from './routes';

export default defineConfig({
  hash: true,
  routes,
  proxy: proxy.dev,
  fastRefresh: true,
  model: {},
  initialState: {},
  request: {},
  antd: {},
  layout: {
    locale: false,
    ...defaultSettings,
  },
  npmClient: 'npm',
  jsMinifier: 'esbuild',
});
