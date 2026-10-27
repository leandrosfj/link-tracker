const { test, expect } = require('@playwright/test');
const path = require('node:path');
const fs = require('node:fs/promises');
const capture = process.env.CAPTURE_SCREENSHOTS === '1';
async function shot(page,name,project){
 if(!capture)return;
 await fs.mkdir('docs/screenshots',{recursive:true});
 await page.screenshot({path:path.join('docs/screenshots',`v0.1.0-${name}-${project}.png`),fullPage:true});
}
test('sign in, inspect activity, create, validate and deactivate a tracked link',async({page},info)=>{
 const errors=[];page.on('pageerror',error=>errors.push(error.message));
 await page.goto('/login');await expect(page.getByRole('heading',{name:'Welcome back'})).toBeVisible();
 await shot(page,'login',info.project.name);
 await page.getByLabel('Password',{exact:true}).fill('intentionally-incorrect-demo-password');
 await page.getByRole('button',{name:'Sign in',exact:true}).click();await expect(page.locator('#login-error')).toContainText('Invalid email or password');
 await shot(page,'login-validation',info.project.name);
 await page.getByLabel('Password',{exact:true}).fill(process.env.DEMO_PASSWORD||'DemoLink2026!');
 await page.getByRole('button',{name:'Sign in',exact:true}).click();await expect(page).toHaveURL(/\/app$/);
 await expect(page.locator('#page-label')).toContainText('links');await expect(page.locator('#links-body tr').first()).toBeVisible();
 const featured=page.getByRole('button',{name:'Autumn collection',exact:true});
 if(await featured.count())await featured.click();
 await expect(page.locator('#daily-counts tr')).toHaveCount(7);await shot(page,'workspace',info.project.name);
 expect(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth)).toBe(true);
 const name=`Portfolio launch ${info.project.name}`;
 await page.getByLabel('Link name',{exact:true}).fill(name);
 await page.getByLabel('Destination URL',{exact:true}).fill('https://unapproved.example.org/products');
 await page.getByLabel('Source',{exact:true}).fill('newsletter');await page.getByLabel('Medium',{exact:true}).fill('email');await page.getByLabel('Campaign',{exact:true}).fill('portfolio-launch');
 await page.getByRole('button',{name:'Create link',exact:true}).click();await expect(page.locator('#create-error')).toContainText('allowed host');
 await shot(page,'destination-validation',info.project.name);
 await page.getByLabel('Destination URL',{exact:true}).fill('https://example.com/products?offer=demo');
 const created=page.waitForResponse(response=>response.url().endsWith('/api/links')&&response.request().method()==='POST'&&response.status()===201);
 await page.getByRole('button',{name:'Create link',exact:true}).click();const newLink=await (await created).json();await expect(page.locator('#create-success')).toBeVisible();
 const row=page.getByRole('row').filter({has:page.locator(`a[href="${newLink.shortUrl}"]`)});await expect(row).toBeVisible();
 await expect(page.locator('#activity-total')).toContainText('0');await shot(page,'new-link-empty-activity',info.project.name);
 const shortUrl=await row.getByRole('link').getAttribute('href');
 await expect.poll(async()=>{const response=await page.request.get(shortUrl,{maxRedirects:0});return response.status();}).toBe(302);
 await page.request.get(shortUrl,{maxRedirects:0});
 await expect.poll(async()=>{await page.getByRole('button',{name:'Refresh',exact:true}).click();return row.locator('td.number').textContent();}).toBe('2');
 await row.getByRole('button',{name,exact:true}).click();await expect(page.locator('#activity-total')).toContainText('2');
 await shot(page,'new-link-activity',info.project.name);
 await page.locator('#deactivate').click();await expect(page.getByRole('dialog')).toBeVisible();await shot(page,'deactivate-confirmation',info.project.name);
 await page.getByRole('button',{name:'Deactivate link',exact:true}).last().click();await expect(row).toContainText('Inactive');
 await expect.poll(async()=>{const response=await page.request.get(shortUrl,{maxRedirects:0});return response.status();},{timeout:8000}).toBe(410);
 await page.getByRole('button',{name:'Sign out',exact:true}).click();await expect(page).toHaveURL(/\/login$/);
 expect(errors).toEqual([]);
});

async function signIn(page) {
 await page.goto('/login');
 await page.getByLabel('Password',{exact:true}).fill(process.env.DEMO_PASSWORD||'DemoLink2026!');
 await page.getByRole('button',{name:'Sign in',exact:true}).click();
 await expect(page).toHaveURL(/\/app$/);
 await expect(page.locator('#daily-counts tr')).toHaveCount(7);
}
test('clears old activity when the selected link statistics fail',async({page})=>{
 await signIn(page);
 const previous=await page.locator('#selected-link').textContent();
 await page.route('**/api/links/*/stats?**',route=>route.abort('failed'));
 await page.locator('#links-body .link-title').nth(1).click();
 await expect(page.locator('#selected-link')).not.toHaveText(previous);
 await expect(page.locator('#stats-error')).toBeVisible();
 await expect(page.locator('#activity-total')).toHaveText('—');
 await expect(page.locator('#daily-counts tr')).toHaveCount(0);
 await expect(page.locator('#click-chart')).toContainText('unavailable');
});
test('keeps the latest period when an older response arrives late',async({page})=>{
 await signIn(page);
 const today=new Date().toISOString().slice(0,10);const oldDate=new Date(today+'T00:00:00Z');oldDate.setUTCDate(oldDate.getUTCDate()-2);const oldFrom=oldDate.toISOString().slice(0,10);
 let release;const gate=new Promise(resolve=>release=resolve);
 await page.route('**/api/links/*/stats?**',async route=>{
  const response=await route.fetch();
  if(new URL(route.request().url()).searchParams.get('from')===oldFrom)await gate;
  await route.fulfill({response});
 });
 const held=page.waitForRequest(request=>request.url().includes('/stats?')&&new URL(request.url()).searchParams.get('from')===oldFrom);
 await page.locator('#from-date').fill(oldFrom);await page.locator('#range-form button').click();await held;
 await page.locator('#from-date').fill(today);await page.locator('#range-form button').click();
 await expect(page.locator('#daily-counts tr')).toHaveCount(1);
 const oldResponse=page.waitForResponse(response=>response.url().includes('/stats?')&&new URL(response.url()).searchParams.get('from')===oldFrom);
 release();await oldResponse;
 await page.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve))));
 await expect(page.locator('#daily-counts tr')).toHaveCount(1);
 await expect(page.locator('#daily-counts tr td').first()).toHaveText(today);
});
