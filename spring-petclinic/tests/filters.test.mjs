import test from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import fs from 'node:fs';
function fixture(method='get'){
 const listeners={};
 const context={document:{addEventListener:(name,fn)=>listeners[name]=fn}};
 vm.runInNewContext(fs.readFileSync('src/main/resources/static/resources/js/filters.js','utf8'),context);
 const fields={page:{value:'4'},previousPage:{value:'2'}};
 const form={method,elements:{namedItem:name=>fields[name]},count:0,closest(){return this;},requestSubmit(){this.count++;listeners.submit({target:this});}};
 const control={type:'select-one',disabled:false,readOnly:false,closest:()=>form,matches:()=>true};
 return {listeners,form,fields,control};
}
test('changing a filter submits once and resets pagination',()=>{const f=fixture();f.listeners.change({target:f.control});assert.equal(f.form.count,1);assert.equal(f.fields.page.value,'0');assert.equal(f.fields.previousPage.value,'0');f.listeners.change({target:f.control});assert.equal(f.form.count,1);});
test('POST forms and read-only controls are not submitted',()=>{const f=fixture('post');f.listeners.change({target:f.control});assert.equal(f.form.count,0);const g=fixture();g.control.readOnly=true;g.listeners.change({target:g.control});assert.equal(g.form.count,0);});
test('replacement forms work through event delegation',()=>{const f=fixture();const replacement={...f.form,count:0};f.control.closest=()=>replacement;f.listeners.change({target:f.control});assert.equal(replacement.count,1);assert.equal(f.form.count,0);});

test('date ranges remain valid when either bound changes',()=>{const f=fixture();f.fields.date={value:'2026-12-01'};f.fields.endDate={value:'2026-11-23'};f.listeners.change({target:f.control});assert.equal(f.fields.endDate.value,'2026-12-01');const g=fixture();g.fields.date={value:'2026-12-01'};g.fields.endDate={...g.control,value:'2026-11-23'};g.listeners.change({target:g.fields.endDate});assert.equal(g.fields.date.value,'2026-11-23');});

test('history calendars keep from/to valid and reset the page',()=>{const f=fixture();f.fields.from={value:'2026-11-23'};f.fields.to={...f.control,value:'2026-11-20'};f.listeners.change({target:f.fields.to});assert.equal(f.fields.from.value,'2026-11-20');assert.equal(f.fields.page.value,'0');assert.equal(f.form.count,1);});
