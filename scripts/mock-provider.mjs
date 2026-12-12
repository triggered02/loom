import http from 'node:http';

const PORT = Number(process.env.MOCK_PORT || 9911);

function json(res, status, body) {
  res.writeHead(status, {
    'Content-Type': 'application/json',
    'Access-Control-Allow-Origin': '*',
  });
  res.end(JSON.stringify(body));
}

const server = http.createServer((req, res) => {
  if (req.method === 'OPTIONS') {
    res.writeHead(204, {
      'Access-Control-Allow-Origin': '*',
      'Access-Control-Allow-Headers': '*',
      'Access-Control-Allow-Methods': '*',
    });
    res.end();
    return;
  }

  if (req.method === 'GET' && req.url === '/v1/models') {
    json(res, 200, { data: [{ id: 'mock-fast' }, { id: 'mock-tools' }] });
    return;
  }

  if (req.method !== 'POST' || req.url !== '/v1/chat/completions') {
    json(res, 404, { error: { message: 'Not found' } });
    return;
  }

  let raw = '';
  req.on('data', (chunk) => (raw += chunk));
  req.on('end', () => {
    let body = {};
    try {
      body = JSON.parse(raw);
    } catch {
      body = {};
    }
    const messages = body.messages || [];
    const tools = body.tools || [];
    const user = [...messages].reverse().find((m) => m.role === 'user')?.content || '';
    const system = messages.filter((m) => m.role === 'system').map((m) => m.content).join('\n');
    const hasTool = tools.some((t) => t.function?.name === 'calculator');
    const toolResult = [...messages].reverse().find((m) => m.role === 'tool');

    res.writeHead(200, {
      'Content-Type': 'text/event-stream',
      'Cache-Control': 'no-cache',
      Connection: 'keep-alive',
      'Access-Control-Allow-Origin': '*',
    });
    const emit = (obj) => res.write(`data: ${JSON.stringify(obj)}\n\n`);
    const text = (value) => emit({ choices: [{ delta: { content: value } }] });
    const finish = () => {
      emit({ choices: [{ finish_reason: 'stop' }] });
      emit({
        choices: [],
        usage: { prompt_tokens: 42, completion_tokens: 18 },
      });
      res.end();
    };

    if (system.toLowerCase().includes('title')) {
      text('Mock provider chat');
      finish();
      return;
    }

    if (toolResult) {
      text(`The calculator returned **${toolResult.content}**. The tool loop works end to end.`);
      finish();
      return;
    }

    if (hasTool && /calculate|2\s*\+\s*2|math/i.test(String(user))) {
      text('I should do that exactly instead of guessing.');
      emit({
        choices: [{
          delta: {
            tool_calls: [{
              index: 0,
              id: 'mock_call_1',
              type: 'function',
              function: { name: 'calculator', arguments: '{"expression":"2+2"}' },
            }],
          },
        }],
      });
      emit({ choices: [{ finish_reason: 'tool_calls' }] });
      res.end();
      return;
    }

    const answer = `Hello from the mock provider.\n\nStreaming works, and this response came through the native Rust OpenAI-compatible adapter.\n\n- Base URL: \`${body.model || 'mock'}\`\n- Messages sent: ${messages.length}\n- Tools exposed: ${tools.length}\n\nIf you ask me to calculate something, I'll call the calculator tool.`;
    const chunks = answer.match(/.{1,18}/gs) || [answer];
    let index = 0;
    const timer = setInterval(() => {
      if (index >= chunks.length) {
        clearInterval(timer);
        finish();
        return;
      }
      text(chunks[index++]);
    }, 18);
  });
});

server.listen(PORT, '127.0.0.1', () => {
  console.log(`Mock OpenAI provider on http://127.0.0.1:${PORT}/v1`);
});
