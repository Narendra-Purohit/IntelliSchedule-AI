import { apiRequest } from './api.js';
import { state } from './state.js';

export function initAssistant() {
    const drawer = document.getElementById('assistantDrawer');
    const messages = document.getElementById('assistantMessages');
    const form = document.getElementById('assistantForm');
    const input = document.getElementById('assistantInput');

    document.getElementById('toggleAssistantBtn').addEventListener('click', () => {
        drawer.classList.toggle('hidden');
    });
    document.getElementById('closeAssistantBtn').addEventListener('click', () => {
        drawer.classList.add('hidden');
    });

    form.addEventListener('submit', async (e) => {
        e.preventDefault();
        const text = input.value.trim();
        if (!text) return;

        appendMessage(messages, text, 'user');
        input.value = '';

        try {
            const res = await apiRequest('/chat', {
                method: 'POST',
                body: JSON.stringify({
                    message: text,
                    role: (state.user?.role || 'student').toLowerCase()
                })
            });
            appendMessage(messages, res.reply || 'No response received.', 'bot');
        } catch (err) {
            appendMessage(messages, `Error: ${err.message}`, 'bot');
        }
    });
}

function appendMessage(container, text, kind) {
    const div = document.createElement('div');
    div.className = `chat-msg ${kind}`;
    div.textContent = text;
    container.appendChild(div);
    container.scrollTop = container.scrollHeight;
}
