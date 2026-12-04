const fs = require('fs');
const readline = require('readline');

async function checkStep() {
  const fileStream = fs.createReadStream('C:\\Users\\Administrator\\.gemini\\antigravity\\brain\\095f2e87-9340-4ef0-95b3-f236c2b75635\\.system_generated\\logs\\transcript_full.jsonl');
  const rl = readline.createInterface({ input: fileStream, crlfDelay: Infinity });
  for await (const line of rl) {
    if (line.includes('"step_index":10216') || line.includes('"step_index":10220') || line.includes('"step_index":10250')) {
      const obj = JSON.parse(line);
      console.log('STEP INDEX:', obj.step_index);
      console.log('CONTENT:', (obj.content || '').slice(0, 1000));
      console.log('THINKING:', (obj.thinking || '').slice(0, 1000));
    }
  }
}
checkStep();
