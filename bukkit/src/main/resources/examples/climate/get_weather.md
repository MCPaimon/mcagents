[NAME]: get_weather
[DESCRIPTION]: Fetches the real-time weather information for a specified location.
[CATEGORIES]: climate
[SCHEMA]:
{
  "type": "object",
  "properties": {
    "location": {
      "type": "string",
      "description": "The city and country to check the weather for (e.g., Bangkok, TH)"
    }
  },
  "required": ["location"]
}