const { defineConfig } = require('@playwright/test');
module.exports = defineConfig({
 testDir:'./tests/browser',fullyParallel:false,workers:1,timeout:45000,
 reporter:[['list']],
 use:{baseURL:process.env.BASE_URL||'http://localhost:8080',locale:'en-US',timezoneId:'UTC',deviceScaleFactor:2,screenshot:'only-on-failure'},
 projects:[{name:'desktop',use:{viewport:{width:1440,height:1080}}},{name:'mobile',use:{viewport:{width:390,height:844},isMobile:true,hasTouch:true}}]
});
