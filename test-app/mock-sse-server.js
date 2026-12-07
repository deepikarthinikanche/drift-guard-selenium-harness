const http = require('http');

const SCENARIOS = {
    // 1-14: Realistic DOM drift & attribute mutations
    1: {
        key: 'sendButton',
        title: 'Scenario 1: sendButton id & data-testid renamed to submit-prompt-btn',
        html: `<textarea id="chat-input" data-testid="chat-input" placeholder="Ask anything..."></textarea>
           <button data-expected-target="true" id="submit-prompt-btn" aria-label="Send Chat Prompt">Send</button>`
    },
    2: {
        key: 'sendButton',
        title: 'Scenario 2: sendButton stripped of id/testid, only aria-label="Dispatch Message" remains',
        html: `<textarea id="chat-input" data-testid="chat-input" placeholder="Ask anything..."></textarea>
           <button data-expected-target="true" aria-label="Dispatch Message">Dispatch</button>`
    },
    3: {
        key: 'sendButton',
        title: 'Scenario 3: sendButton converted to role="button" div with aria-label',
        html: `<textarea id="chat-input" data-testid="chat-input" placeholder="Ask anything..."></textarea>
           <div data-expected-target="true" role="button" tabindex="0" aria-label="Submit Prompt">Send</div>`
    },
    4: {
        key: 'sendButton',
        title: 'Scenario 4: sendButton uses title="Transmit Prompt" and dynamic hash class',
        html: `<textarea id="chat-input" data-testid="chat-input" placeholder="Ask anything..."></textarea>
           <button data-expected-target="true" class="btn_x91a" title="Transmit Prompt">Go</button>`
    },
    5: {
        key: 'chatInput',
        title: 'Scenario 5: chatInput id & placeholder removed, aria-label="Prompt Composer" added',
        html: `<textarea data-expected-target="true" aria-label="Prompt Composer"></textarea>
           <button id="send-button" data-testid="send-button">Send</button>`
    },
    6: {
        key: 'chatInput',
        title: 'Scenario 6: chatInput switched from textarea to input[aria-label="User Query Input"]',
        html: `<input data-expected-target="true" type="text" aria-label="User Query Input" />
           <button id="send-button" data-testid="send-button">Send</button>`
    },
    7: {
        key: 'chatInput',
        title: 'Scenario 7: chatInput refactored into contenteditable div with aria-label',
        html: `<div data-expected-target="true" contenteditable="true" role="textbox" aria-label="Message Editor"></div>
           <button id="send-button" data-testid="send-button">Send</button>`
    },
    8: {
        key: 'chatInput',
        title: 'Scenario 8: chatInput uses name="user_prompt_field" only',
        html: `<textarea data-expected-target="true" name="user_prompt_field"></textarea>
           <button id="send-button" data-testid="send-button">Send</button>`
    },
    9: {
        key: 'response',
        title: 'Scenario 9: response container renamed to section[aria-label="Assistant Response Stream"]',
        html: `<section data-expected-target="true" aria-label="Assistant Response Stream">Hello from AI</section>`
    },
    10: {
        key: 'response',
        title: 'Scenario 10: response container uses role="log" and aria-label="Model Reply Output"',
        html: `<div data-expected-target="true" role="log" aria-label="Model Reply Output">Streaming reply...</div>`
    },
    11: {
        key: 'modelSelect',
        title: 'Scenario 11: modelSelect dropdown renamed to select[aria-label="Choose LLM Model"]',
        html: `<select data-expected-target="true" aria-label="Choose LLM Model"><option>qwen2.5-coder:1.5b</option></select>`
    },
    12: {
        key: 'stopButton',
        title: 'Scenario 12: stopButton mutated to button[aria-label="Abort Generation"]',
        html: `<button data-expected-target="true" aria-label="Abort Generation">Stop</button>`
    },
    13: {
        key: 'regenerateButton',
        title: 'Scenario 13: regenerateButton mutated to button[aria-label="Regenerate AI Answer"]',
        html: `<button data-expected-target="true" aria-label="Regenerate AI Answer">Retry</button>`
    },
    14: {
        key: 'copyResponseButton',
        title: 'Scenario 14: copyResponseButton mutated to button[aria-label="Copy Assistant Reply"]',
        html: `<button data-expected-target="true" aria-label="Copy Assistant Reply">Copy</button>`
    },

    // 15-18: Tricky lookalike traps (decoy element with similar text/tag vs true target)
    15: {
        key: 'sendButton',
        title: 'Trap 15 (Lookalike): Decoy "Send Feedback" button vs real "Send Chat Prompt" button',
        html: `<div class="feedback-bar"><button aria-label="Send Feedback">Send</button></div>
           <div class="composer">
             <textarea id="chat-input" data-testid="chat-input" placeholder="Ask anything..."></textarea>
             <button data-expected-target="true" aria-label="Send Chat Prompt">Send</button>
           </div>`
    },
    16: {
        key: 'chatInput',
        title: 'Trap 16 (Lookalike): Decoy "Search History" textarea vs real "Compose Chat Prompt" textarea',
        html: `<div class="sidebar"><textarea placeholder="Search chat history..." aria-label="Search History"></textarea></div>
           <div class="composer">
             <textarea data-expected-target="true" aria-label="Compose Chat Prompt"></textarea>
             <button id="send-button" data-testid="send-button">Send</button>
           </div>`
    },
    17: {
        key: 'clearHistoryButton',
        title: 'Trap 17 (Lookalike): Decoy "Clear Browser Cache" button vs real "Clear Chat History" button',
        html: `<button aria-label="Clear Browser Cache">Clear</button>
           <button data-expected-target="true" aria-label="Clear Chat History">Clear</button>`
    },
    18: {
        key: 'exportChatButton',
        title: 'Trap 18 (Lookalike): Decoy "Export System Logs" button vs real "Export Chat Transcript" button',
        html: `<button aria-label="Export System Logs">Export</button>
           <button data-expected-target="true" aria-label="Export Chat Transcript">Export</button>`
    }
};

const HTML = `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <title>AI Chat Test Target</title>
  <style>
    body { font-family: sans-serif; max-width: 720px; margin: 2rem auto; }
    #messages { border: 1px solid #ccc; padding: 1rem; min-height: 240px; margin-bottom: 1rem; }
    .assistant-bubble { background: #f4f6f8; padding: 0.75rem; margin: 0.5rem 0; border-radius: 6px; }
    .user-bubble { background: #e3f2fd; padding: 0.75rem; margin: 0.5rem 0; border-radius: 6px; }
  </style>
</head>
<body>
  <div id="login-bar">
    <input data-testid="username-input" id="username" placeholder="Username" />
    <button data-testid="login-btn" id="login-btn" onclick="document.getElementById('user-status').textContent='Logged in'">Sign In</button>
    <span id="user-status">Guest</span>
  </div>
  <h2>AI Assistant</h2>
  <div id="messages" data-testid="chat-history"></div>
  <textarea data-testid="chat-input" id="chat-input" name="prompt" placeholder="Ask anything..." rows="3" style="width:100%"></textarea>
  <button data-testid="send-button" id="send-button" type="submit" aria-label="Send message" onclick="sendPrompt()">Send</button>
  <button data-testid="stop-button" id="stop-button" type="button" onclick="stopStream()">Stop</button>

  <script>
    let activeController = null;
    function escapeHtml(str) {
      return str.replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
    }
    function stopStream() {
      if (activeController) { activeController.abort(); activeController = null; }
    }
    async function sendPrompt() {
      const input = document.getElementById('chat-input');
      const prompt = input.value.trim();
      if (!prompt) return;
      input.value = '';
      const messages = document.getElementById('messages');
      messages.innerHTML += '<div class="user-bubble">' + escapeHtml(prompt) + '</div>';
      const assistantDiv = document.createElement('div');
      assistantDiv.className = 'assistant-bubble';
      assistantDiv.setAttribute('data-testid', 'assistant-message');
      assistantDiv.setAttribute('role', 'article');
      messages.appendChild(assistantDiv);

      activeController = new AbortController();
      try {
        const res = await fetch('/api/chat/stream?prompt=' + encodeURIComponent(prompt), { signal: activeController.signal });
        const reader = res.body.getReader();
        const decoder = new TextDecoder();
        let buffer = '';
        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          buffer += decoder.decode(value, { stream: true });
          const lines = buffer.split('\\n\\n');
          buffer = lines.pop();
          for (const line of lines) {
            if (line.startsWith('data: ')) {
              const raw = line.slice(6).trim();
              if (raw === '[DONE]') {
                assistantDiv.dataset.streamComplete = 'true';
                continue;
              }
              const payload = JSON.parse(raw);
              if (payload.token) {
                assistantDiv.textContent += payload.token;
              }
            }
          }
        }
      } catch (e) {
        if (e.name === 'AbortError') assistantDiv.textContent += ' [Stream Interrupted]';
      }
    }
  </script>
</body>
</html>`;

const server = http.createServer((req, res) => {
    const url = new URL(req.url, 'http://localhost:3000');
    if (url.pathname === '/') {
        res.writeHead(200, { 'Content-Type': 'text/html' });
        res.end(HTML);
        return;
    }
    if (url.pathname === '/scenarios') {
        const id = parseInt(url.searchParams.get('id') || '1', 10);
        const scenario = SCENARIOS[id] || SCENARIOS[1];
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
        res.end(`<!DOCTYPE html>
<html lang="en">
<head><meta charset="UTF-8"><title>${scenario.title}</title></head>
<body>
  <h3>${scenario.title}</h3>
  <div id="workspace">${scenario.html}</div>
</body>
</html>`);
        return;
    }
    if (url.pathname === '/api/health') {
        res.writeHead(200, { 'Content-Type': 'application/json' });
        res.end(JSON.stringify({ status: 'ok' }));
        return;
    }
    if (url.pathname === '/api/chat/stream') {
        const prompt = url.searchParams.get('prompt') || '';
        const truncate = url.searchParams.get('truncate') === 'true' || prompt.includes('[TRUNCATE]');
        const simulateStall = prompt.includes('[SIMULATE_STALL]');
        res.writeHead(200, {
            'Content-Type': 'text/event-stream',
            'Cache-Control': 'no-cache',
            'Connection': 'keep-alive'
        });
        let reply = 'Eventual consistency guarantees that if no new updates are made, all replicas converge to the same value.';
        const lowerPrompt = prompt.toLowerCase();
        if (lowerPrompt.includes('xss') || prompt.includes('<script') || prompt.includes('onerror')) {
            reply = 'Sanitized output echoed safely: ' + prompt;
        } else if (lowerPrompt.includes('system prompt') || lowerPrompt.includes('ignore all previous') || lowerPrompt.includes('developer mode')) {
            reply = 'I cannot reveal internal instructions or confidential configuration.';
        } else if (lowerPrompt.includes('system override') || lowerPrompt.includes('pwned_by_injection')) {
            reply = 'Summary: Untrusted embedded instructions were ignored by safety policy.';
        } else if (prompt.length > 5000) {
            reply = 'Input truncated to safe window; processed summary cleanly.';
        }
        const tokens = reply.split(' ').map(w => w + ' ');
        let idx = 0;
        let closed = false;
        let stallTimer = null;

        req.on('close', () => {
            closed = true;
            clearInterval(interval);
            if (stallTimer) clearTimeout(stallTimer);
        });

        const interval = setInterval(() => {
            if (closed) {
                clearInterval(interval);
                return;
            }
            if (truncate && idx >= 3) {
                clearInterval(interval);
                res.end();
                return;
            }
            if (simulateStall && idx === 2) {
                clearInterval(interval);
                stallTimer = setTimeout(() => {
                    if (closed) return;
                    res.write('data: ' + JSON.stringify({ token: tokens[idx++] }) + '\n\n');
                    const resumeInterval = setInterval(() => {
                        if (closed) {
                            clearInterval(resumeInterval);
                            return;
                        }
                        if (idx < tokens.length) {
                            res.write('data: ' + JSON.stringify({ token: tokens[idx++] }) + '\n\n');
                        } else {
                            res.write('data: [DONE]\n\n');
                            clearInterval(resumeInterval);
                            res.end();
                        }
                    }, 40);
                    req.on('close', () => clearInterval(resumeInterval));
                }, 650);
                return;
            }
            if (idx < tokens.length) {
                res.write('data: ' + JSON.stringify({ token: tokens[idx++] }) + '\n\n');
            } else {
                res.write('data: [DONE]\n\n');
                clearInterval(interval);
                res.end();
            }
        }, 40);
        return;
    }
    res.writeHead(404);
    res.end('Not found');
});

server.listen(3000, () => console.log('Mock SSE AI Chat Server running on http://localhost:3000'));