const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { spawn } = require('node:child_process');
const { pathToFileURL } = require('node:url');
const html = path.resolve(__dirname, '../../app/src/main/assets/calculator.html');
const executable = process.env.CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const source = fs.readFileSync(html,'utf8');
new Function(source.split('<script>')[1].split('</script>')[0]);
assert(!/<(?:script|link|img)\b[^>]*(?:src|href)=["']https?:/i.test(source));
const profile = fs.mkdtempSync(path.join(__dirname,'browser-profile-'));
const chrome = spawn(executable,[
  '--headless=new','--no-first-run','--disable-background-networking','--disable-gpu',
  '--remote-debugging-port=0','--user-data-dir='+profile,'about:blank'
],{windowsHide:true,stdio:'ignore'});
const pause = ms => new Promise(resolve => setTimeout(resolve,ms));
let socket;
async function run() {
  const portFile = path.join(profile,'DevToolsActivePort');
  for (let i = 0; i < 80 && !fs.existsSync(portFile); i++) await pause(125);
  const port = fs.readFileSync(portFile,'utf8').split('\n')[0];
  const [target] = await fetch('http://127.0.0.1:'+port+'/json/list').then(r=>r.json());
  const pending = new Map();
  let id = 0;
  socket = new WebSocket(target.webSocketDebuggerUrl);
  socket.addEventListener('message',event => {
    const data = JSON.parse(event.data);
    if(data.method==='Log.entryAdded')console.log(data.params.entry.text);
    const command = pending.get(data.id);
    if (!command) return;
    pending.delete(data.id);
    if (data.error) command.reject(new Error(data.error.message));
    else command.resolve(data.result);
  });
  await new Promise((resolve,reject) => {
    socket.addEventListener('open',resolve,{once:true});
    socket.addEventListener('error',reject,{once:true});
  });
  function send(method,params = {}) {
    return new Promise((resolve,reject) => {
      pending.set(++id,{resolve,reject});
      socket.send(JSON.stringify({id,method,params}));
    });
  }
  async function js(expression) {
    const data = await send('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true});
    if (data.exceptionDetails) throw new Error(data.exceptionDetails.exception?.description || data.exceptionDetails.text);
    return data.result.value;
  }
  const click = selector => js('document.querySelector('+JSON.stringify(selector)+').click()');
  const key = name => click('#keyboard section:first-child button[aria-label="'+name+'"]');
  const named = (selector,label) => js('[...document.querySelectorAll('+JSON.stringify(selector)+')].find(node=>node.textContent.trim()==='+JSON.stringify(label)+').click()');
  const sectionName = () => js('document.querySelector("#tools [aria-pressed=true]").ariaLabel');
  const heading = () => js('document.querySelector("#utility-title").textContent');
  const answer = () => js('document.querySelector("#answer").textContent');
  const drawer = () => click('#open-drawer');
  const page = async title => {
    await drawer();
    await js('[...document.querySelectorAll(".menu-row")].find(node=>node.lastChild.textContent==='+JSON.stringify(title)+').click()');
    assert.equal(await heading(),title);
  };
  async function shot(name) {
    const {data} = await send('Page.captureScreenshot',{format:'png'});
    fs.writeFileSync(path.join(__dirname,name),Buffer.from(data,'base64'));
  }
  await send('Log.enable');
  await send('Emulation.setDeviceMetricsOverride',{width:412,height:880,deviceScaleFactor:1,mobile:true});
  await send('Emulation.setFocusEmulationEnabled',{enabled:true});
  await send('Page.navigate',{url:pathToFileURL(html).href});
  for (let i=0;i<60 && await js('document.documentElement.dataset.ready') !== 'true';i++) await pause(100);
  assert.equal(await js('document.documentElement.dataset.ready'),'true');






await click('#skip-brand-splash');await pause(200);
for (const digit of '79+17+5+2') await js('press('+JSON.stringify(digit)+')');
const completeHistory = await js('JSON.stringify(history)');
await js("press('+')");
assert.equal(await answer(), '= 103');
assert.equal(await js('serializeTokens(tokens)'), '79+17+5+2+');
assert.equal(await js('cursor === tokens.length && !confirmed'), true);
assert.equal(await js('JSON.stringify(history)'), completeHistory);
await js("press('4')");
assert.equal(await answer(), '= 107');
await click('#delete');
assert.equal(await answer(), '= 103');
for (const op of ['−','×','÷']) {
  await js('replaceExpression("2+3×4");press('+JSON.stringify(op)+')');
  assert.equal(await answer(), '= 14');
}
await js('replaceExpression("1÷2+")');
assert.equal(await answer(), '= 0.5');
assert.equal(await js('document.getElementById("exact-answer").hidden'), false);
for (const input of ['+', '−', '2×+', '1÷0+']) {
  await js('replaceExpression('+JSON.stringify(input)+')');
  assert.equal(await answer(), '');
}
console.log('PASS running subtotal, continued input, deletion, exact fraction and history');
const enter = seq => js("replaceExpression('');[..."+JSON.stringify(seq)+"].forEach(k=>press(k));$('answer').textContent");
for (const [seq, expected] of [
  ['0.1+0.2−0.3=', '0'], ['0.3−0.1−0.2','0'], ['1.23+4.56−5.79','0'],
  ['0.000001÷1000000','1e-12'], ['9999999999999999−9999999999999998','1'],
  ['1e-350÷2e-350','0.5'], ['9999999999999999<10000000000000000','1'], ['0.1+0.2>0.3','0'],
  ['10000000000000000+1−10000000000000000','1'], ['9999999999999999','9,999,999,999,999,999'],
  ['10000000000000000+1=−10000000000000000=','1'], ['999999999999+1=÷2=','500,000,000,000'],
  ['1÷3=×3=', '1'], ['7÷3=×3=', '7'], ['−1÷3=×3=', '-1'], ['1÷3==+1÷3=×3=', '2'],
  ['1÷2=+0.1=', '0.6'], ['1÷3=÷2=×6=', '1'], ['(2+3+', '5'],
  ['2×(3+4+', '14'], ['2×(3+(4+5+', '24'], ['(1÷2+', '0.5']
]) assert.equal(await enter(seq), '= '+expected, seq);
assert.equal(await js("$('exact-answer').hidden"),false);
assert.equal(await js("history.some(h=>h.expression==='(1÷2+)')"),false);
await js("press('=')");
assert.equal(await js("$('exact-answer').hidden && !$('exact-answer').textContent && $('stash').hidden && !$('stash').dataset.value"),true);
await js("savedResults=[];$('stash').click()");
assert.equal(await js('savedResults.length'),0);
await js("press('4')");
assert.equal(await answer(),'= 4.5');
await enter('1÷3=×3=');
await js("window.chain=clone(tokens);replaceExpression('7+8');press('=');tokens=clone(window.chain);confirmed=false;drawExpression()");
assert.equal(await answer(),'= 1');
await js("calculationOptions.decimals=2");
assert.equal(await enter('1÷7=×7='),'= 1');
await js("calculationOptions.decimals=10;calculationOptions.float='scientific'");
assert.equal(await enter('9999999999999999=−9999999999999998='),'= 1e+0');
await js("calculationOptions.float='auto'");
console.log('PASS exact arithmetic, continuation, grouped subtotals and error recovery');
// Compare the visible caret with the bundled font's bracket, relative to the baseline.
await js("replaceExpression('55÷30×29');press(')')");
assert.equal(await js('serializeTokens(tokens)'), '(55÷30×29)');
const alignment = await js(`(() => {
  const ctx = document.createElement('canvas').getContext('2d');
  return [10, 9, 1, 0, 2].map(index => {
    cursor = index;
    drawExpression();
    const caret = document.querySelector('#expression .cursor');
    const style = getComputedStyle(caret, '::after');
    const boxHeight = parseFloat(style.height);
    const scaleY = style.transform === 'none' ? 1 : new DOMMatrix(style.transform).d;
    const height = boxHeight * scaleY;
    const bottom = -parseFloat(style.verticalAlign) + (height - boxHeight) / 2;
    const glyph = index <= 1 ? '(' : ')';
    ctx.font = '1000px ' + style.fontFamily;
    const metrics = ctx.measureText(glyph);
    const scale = parseFloat(style.fontSize) / 1000;
    return {index, height, bottom, top:bottom-height,
      glyphTop:-metrics.actualBoundingBoxAscent*scale, glyphBottom:metrics.actualBoundingBoxDescent*scale};
  });
})()`);
for (const {index, height, bottom, top, glyphTop, glyphBottom} of alignment) {
  if (index === 2) assert(height < glyphBottom - glyphTop, 'Digit caret should stay compact');
  else assert(Math.abs(top-glyphTop)<0.5 && Math.abs(bottom-glyphBottom)<0.5, 'Bracket caret at '+index);
}
console.log('PASS caret on both sides of typed and auto-inserted parentheses');
async function checkGroupBrace(selector) {
  const geometry = await js(`(async () => {
    await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
    const group = document.querySelector(${JSON.stringify(selector)});
    const path = group.querySelector('.group-brace path');
    const shape = path.getBoundingClientRect();
    const rows = group.querySelector('.group-rows').getBoundingClientRect();
    const scale = path.getScreenCTM();
    return {
      height: shape.height, gap: rows.left - shape.right,
      centerOffset: (shape.top + shape.bottom - rows.top - rows.bottom) / 2,
      scaleX: scale.a, scaleY: scale.d
    };
  })()`);
  assert(geometry.height > 0 && geometry.gap > 0, 'Brace must be visible and clear of the formulas');
  assert(Math.abs(geometry.centerOffset) < 1, 'Brace must center on the row group');
  assert(Math.abs(geometry.scaleX - geometry.scaleY) < .001, 'Brace hooks must scale uniformly');
  return geometry;
}
await js('replaceExpression([...("12+8\\n21÷3")])');
const shortBrace = await checkGroupBrace('#expression .expression-group');
await js('replaceExpression([...("13+29\\n45×6\\n128÷8\\n144−25\\n25×4\\n36÷3")])');
const longBrace = await checkGroupBrace('#expression .expression-group');
assert(longBrace.height > shortBrace.height * 2);
await js('document.querySelector("#expression .group-row").style.minHeight="90px"');
const resizedBrace = await checkGroupBrace('#expression .expression-group');
assert(resizedBrace.height > longBrace.height + 40);
assert(Math.abs(resizedBrace.scaleX - longBrace.scaleX) < .001, 'Only the straight stems should grow');
console.log('PASS short, tall and dynamically resized formula braces');
const parity=await js('(()=>{const sources=["y-x","x^2+y^2-4","((x-1)/2)^2-((y+2)/3)^2-1","y-(x^2+x)","y-2^x","y-logbase(2,x)","y-root(3,x)","y-sin(x)","y-(abs(x)+sqrt(x))","y-(-x^2)","y-2^-x","y-50%x","y-3!x","y-log10(x)","y-arctan(x)"];let count=0;for(const source of sources){const fn=compileGraphExpression(source);for(const x of [-3,-.5,0,.5,2,30])for(const y of [-2,0,1]){let expected;try{expected=evaluate(source,{x,y});}catch{continue;}const actual=fn(x,y);if(Math.abs(actual-expected)>1e-10*Math.max(1,Math.abs(expected)))throw Error(source+" expected "+expected+" got "+actual);count++;}}return count;})()');
assert(parity>200);console.log('Numeric compiler parity',parity);
await js('replaceExpression(String());insertFormulaPreset("k*x+b",true);insertFormulaPreset("a*x^2+b*x+c",true);insertFormulaPreset("a^x",true);history=[{date:"2026/11/25",expression:readableHistoryExpression(),rawTokens:clone(tokens),result:"0；0；1"},{date:"2026/11/25",expression:"1/2",rawTokens:[{key:"a/b",fields:["1","2"]}],result:"0.5",exact:"1/2"},{date:"2026/11/25",expression:"449149123456789",result:"4.4914912346e+14"}];openPage("历史记录");void 0;');
await pause(150);
const bounds=await js('(()=>{const group=document.querySelector(".history-math .expression-group"),rows=group.querySelector(".group-rows").getBoundingClientRect(),brace=group.querySelector(".group-brace").getBoundingClientRect(),equal=group.parentElement.querySelector(".history-equals").getBoundingClientRect();return {brace:[brace.x,brace.right,brace.top,brace.bottom],rows:[rows.x,rows.right,rows.top,rows.bottom],equal:[equal.x,equal.right]};})()');
assert(bounds.brace[1]<=bounds.rows[0]);assert(bounds.equal[0]>=bounds.rows[1]);
assert(Math.abs(bounds.brace[2]-bounds.rows[2])<2);assert(Math.abs(bounds.brace[3]-bounds.rows[3])<2);
await checkGroupBrace('.history-math .expression-group');
for(const theme of ['light','dark']){await js('setTheme('+JSON.stringify(theme)+')');await shot('history-group-fixed-'+theme+'.png');}
await click('#back');
for(const width of [360,412,480]){
await send('Emulation.setDeviceMetricsOverride',{width,height:880,deviceScaleFactor:1,mobile:true});
for(const theme of ['light','dark']){await js('setTheme('+JSON.stringify(theme)+');savedResults=["449149123456789"];drawSavedResults()');
const geometry=await js('(()=>{const bar=document.querySelector(".edit-tools").getBoundingClientRect();return {height:bar.height,buttons:[...document.querySelectorAll(".edit-tools>.icon")].map(n=>{const r=n.getBoundingClientRect();return[r.top,r.height,r.top+r.height/2]})};})()');
assert.equal(geometry.height,36);assert(geometry.buttons.every(r=>r[1]===34&&Math.abs(r[2]-geometry.buttons[0][2])<.1));}}
await send('Emulation.setDeviceMetricsOverride',{width:412,height:880,deviceScaleFactor:1,mobile:true});await shot('toolbar-reference-dark.png');
await js('replaceExpression(String());insertFormulaPreset("k*x+b",true)');
await named('#formula-actions button','绘制图像');await pause(100);
await js('window.nativeCalls=0;window.originalEvaluate=evaluate;evaluate=()=>{nativeCalls++;throw Error("Sampling must not use general evaluator")};');
await click('[aria-label="放大图像"]');await pause(100);
assert.equal(await js('nativeCalls'),0);assert((await js('document.querySelector(".curve").getAttribute("d").length'))>100);
await js('evaluate=window.originalEvaluate;');
console.log('PASS grouped history braces, results, fractions, numeric fonts, shared 36px toolbar at three widths, and graph sampling without general evaluator');
}
run().catch(error=>{console.error(error);process.exitCode=1;}).finally(()=>{socket?.close();chrome.kill();});
