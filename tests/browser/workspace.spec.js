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
 await page.getByLabel('Password',{exact:true}).fill(process.env.DEMO_PASSWORD||'DemoLink2026!');
 await page.getByRole('button',{name:'Sign in',exact:true}).click();await expect(page).toHaveURL(/\/app$/);
 await expect(page.locator('#page-label')).toContainText('links');await expect(page.getByRole('button',{name:'Autumn collection',exact:true})).toBeVisible();
 await expect(page.locator('#daily-counts tr')).toHaveCount(7);await shot(page,'workspace',info.project.name);
 expect(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth)).toBe(true);
 const name=`Portfolio launch ${info.project.name}`;
 await page.getByLabel('Link name',{exact:true}).fill(name);
 await page.getByLabel('Destination URL',{exact:true}).fill('https://unapproved.example.org/products');
 await page.getByLabel('Source',{exact:true}).fill('newsletter');await page.getByLabel('Medium',{exact:true}).fill('email');await page.getByLabel('Campaign',{exact:true}).fill('portfolio-launch');
 await page.getByRole('button',{name:'Create link',exact:true}).click();await expect(page.locator('#create-error')).toContainText('allowed host');
 await shot(page,'destination-validation',info.project.name);
 await page.getByLabel('Destination URL',{exact:true}).fill('https://example.com/products?offer=demo');
 await page.getByRole('button',{name:'Create link',exact:true}).click();await expect(page.locator('#create-success')).toBeVisible();
 const row=page.getByRole('row').filter({has:page.getByRole('button',{name,exact:true})});await expect(row).toBeVisible();
 const shortUrl=await row.getByRole('link').getAttribute('href');
 await expect.poll(async()=>{const response=await page.request.get(shortUrl,{maxRedirects:0});return response.status();}).toBe(302);
 await page.request.get(shortUrl,{maxRedirects:0});
 await expect.poll(async()=>{await page.getByRole('button',{name:'Refresh',exact:true}).click();return row.locator('td.number').textContent();}).toBe('2');
 await page.getByRole('button',{name,exact:true}).click();await expect(page.locator('#activity-total')).toContainText('2');
 await shot(page,'new-link-activity',info.project.name);
 await page.locator('#deactivate').click();await expect(page.getByRole('dialog')).toBeVisible();await shot(page,'deactivate-confirmation',info.project.name);
 await page.getByRole('button',{name:'Deactivate link',exact:true}).last().click();await expect(row).toContainText('Inactive');
 await expect.poll(async()=>{const response=await page.request.get(shortUrl,{maxRedirects:0});return response.status();},{timeout:8000}).toBe(410);
 await page.getByRole('button',{name:'Sign out',exact:true}).click();await expect(page).toHaveURL(/\/login$/);
 expect(errors).toEqual([]);
});
