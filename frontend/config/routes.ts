export default [
  { path: '/', redirect: '/overview' },
  { path: '/overview', name: 'Overview', component: './Overview' },
  { path: '/recommendations', name: 'Recommendations', component: './Recommendations' },
  { path: '/anomalies', name: 'Anomalies', component: './Anomalies' },
  { path: '/reports', name: 'Reports', component: './Reports' },
  { path: '*', layout: false, component: '404' },
];
