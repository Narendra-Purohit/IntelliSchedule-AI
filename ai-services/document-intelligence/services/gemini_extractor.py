import os
import time

from dotenv import load_dotenv
from google import genai
from google.genai import types

from schemas.academic import AcademicDocument


load_dotenv()


class GeminiExtractor:

    def __init__(self):

        # -----------------------------------------
        # Load Gemini API configuration
        # -----------------------------------------

        api_key = os.getenv("GEMINI_API_KEY")

        if not api_key:
            raise ValueError(
                "GEMINI_API_KEY is not configured"
            )

        self.model = os.getenv(
            "GEMINI_MODEL",
            "gemini-2.5-flash"
        )
        self.fallback_model = os.getenv(
            "GEMINI_FALLBACK_MODEL",
            "gemini-3.5-flash-lite"
        )

        self.client = genai.Client(
            api_key=api_key,
            http_options=types.HttpOptions(timeout=60000)
        )

        print(
            f"GeminiExtractor initialized "
            f"with model: {self.model}"
        )

    def extract(
        self,
        document_text: str
    ) -> AcademicDocument:

        print("GEMINI EXTRACTION STARTED")

        # -----------------------------------------
        # Validate input
        # -----------------------------------------

        if not document_text or not document_text.strip():
            raise ValueError(
                "Document text is empty"
            )

        # -----------------------------------------
        # Prompt
        # -----------------------------------------

        prompt = f"""
You are the Document Intelligence component
of IntelliSchedule AI.

Your job is to extract academic scheduling
information from the provided document.

IMPORTANT RULES:

1. Extract ONLY information explicitly present
   in the document.

2. Do NOT invent information.

3. Do NOT guess missing values.

4. Do NOT modify or assume values.

5. If information is missing, use null where
   allowed or an empty list.

6. Return data according to the
   AcademicDocument schema.

Extract the following information whenever
present:

- Institution information
- Department
- Academic program
- Semester
- Academic year
- Sections
- Student strength
- Class coordinators
- Subjects
- Subject codes
- Subject type
- Credits
- Periods per week
- Faculty
- Faculty availability
- Faculty unavailable slots
- Rooms
- Room type
- Room capacity
- Room availability
- Special room requirements
- Time slots
- Hard constraints
- Soft constraints
- Section-specific requirements
- Existing timetable records

The extracted data will be used by an
Intelligent Timetable Generation System.

DOCUMENT:

{document_text}
"""

        # -----------------------------------------
        # Retry configuration
        # -----------------------------------------

        max_retries = 3
        base_delay = 2

        # -----------------------------------------
        # Gemini request
        # -----------------------------------------

        models_to_try = [self.model]
        if self.fallback_model and self.fallback_model != self.model:
            models_to_try.append(self.fallback_model)

        last_error = None
        for active_model in models_to_try:
            for attempt in range(1, max_retries + 1):
                try:
                    print(f"Gemini request [{active_model}] attempt {attempt}/{max_retries}")

                    response = self.client.models.generate_content(
                        model=active_model,
                        contents=prompt,
                        config=types.GenerateContentConfig(
                            response_mime_type="application/json",
                            response_schema=AcademicDocument,
                        ),
                    )

                    if not response.text:
                        raise ValueError("Gemini returned an empty response")

                    return AcademicDocument.model_validate_json(response.text)

                except Exception as e:
                    last_error = e
                    error_message = str(e)
                    print(f"Gemini request [{active_model}] failed: {error_message}")

                    temporary_error = (
                        "503" in error_message
                        or "UNAVAILABLE" in error_message
                        or "500" in error_message
                        or "429" in error_message
                    )
                    if not temporary_error:
                        break
                    if attempt < max_retries:
                        delay = base_delay * (2 ** (attempt - 1))
                        time.sleep(delay)

        raise RuntimeError(f"Gemini extraction failed across models {models_to_try}: {last_error}") from last_error