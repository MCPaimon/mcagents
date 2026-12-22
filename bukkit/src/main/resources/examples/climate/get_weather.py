import sys
import json
import urllib.request
import urllib.parse

def main():
    if len(sys.argv) < 2:
        print("Error: Missing JSON argument payload.")
        return

    try:
        # The Java plugin passes the AI's arguments as a JSON string in argv[1]
        args = json.loads(sys.argv[1])
        location = args.get("location", "Bangkok")

        # Encode location for URL safely (e.g., converting spaces to %20)
        safe_location = urllib.parse.quote(location)
        
        # We use wttr.in with '?format=j1' to get a rich JSON response back
        url = f"https://wttr.in/{safe_location}?format=j1"
        
        # Send a real-time HTTP Request via Python's built-in urllib
        req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'})
        with urllib.request.urlopen(req, timeout=10) as response:
            data = json.loads(response.read().decode())
            
            # Extract real-time weather information from the JSON data
            current_condition = data['current_condition'][0]
            temp_c = current_condition['temp_C']
            weather_desc = current_condition['weatherDesc'][0]['value']
            humidity = current_condition['humidity']
            wind_speed = current_condition['windspeedKmph']

            # Print the formatted result back to the Java plugin/AI agent
            print(f"Real-time weather for {location}: {temp_c}°C, {weather_desc}. Humidity: {humidity}%, Wind Speed: {wind_speed} km/h.")
        
    except urllib.error.URLError as e:
        print(f"API Error: Unable to fetch weather data from service ({e.reason}).")
    except KeyError:
        print("Error: Received unexpected JSON structure from weather API.")
    except json.JSONDecodeError:
        print("Error: Invalid JSON payload received from Java plugin.")
    except Exception as e:
        print(f"Error executing real-time python weather tool: {str(e)}")

if __name__ == "__main__":
    main()
