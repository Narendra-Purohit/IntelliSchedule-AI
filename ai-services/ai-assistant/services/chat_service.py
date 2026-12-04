"""Gemini chat orchestrator service."""
import asyncio
import logging
from google import genai
from google.genai import types
from services.timetable_client import TimetableQueryClient
from services.prompt_builder import SystemPromptBuilder
from config import settings

logger = logging.getLogger("ai-assistant")


class GeminiChatService:
    def __init__(self):
        self.client = TimetableQueryClient()
        self._genai_client = (
            genai.Client(
                api_key=settings.gemini_api_key,
                http_options=types.HttpOptions(timeout=30000),
            )
            if settings.gemini_api_key
            else None
        )

    def _call_gemini_sync(self, system_prompt: str, user_message: str) -> str:
        models = [settings.gemini_model]
        if settings.gemini_fallback_model and settings.gemini_fallback_model != settings.gemini_model:
            models.append(settings.gemini_fallback_model)

        last_exc = None
        for model_name in models:
            try:
                response = self._genai_client.models.generate_content(
                    model=model_name,
                    contents=user_message,
                    config=types.GenerateContentConfig(
                        system_instruction=system_prompt,
                        temperature=0.2,
                    ),
                )
                text = (response.text or "").strip()
                if text:
                    return text
            except Exception as exc:
                last_exc = exc
                logger.warning("Gemini model %s failed: %s", model_name, exc)

        if last_exc:
            raise last_exc
        return ""

    async def answer_query(self, user_message: str, user_role: str = "student") -> str:
        schedule = await self.client.get_schedule()
        system_prompt = SystemPromptBuilder.build_system_prompt(schedule, user_role)

        if self._genai_client is not None:
            try:
                reply = await asyncio.to_thread(self._call_gemini_sync, system_prompt, user_message)
                if reply:
                    return reply
            except Exception as exc:
                logger.warning("Gemini API call failed, falling back to local summary: %s", exc)

        if not schedule:
            return (
                f"No active timetable entries were found for your query ('{user_message}'). "
                "Generate or upload a timetable first, or configure GEMINI_API_KEY for conversational AI."
            )

        return (
            f"Found {len(schedule)} scheduled classes in the timetable. "
            f"Configure GEMINI_API_KEY to enable full conversational answers for '{user_message}'."
        )
