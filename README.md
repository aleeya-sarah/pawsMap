# pawsMap
Community stray animal map: Android (Kotlin) app with a Flask and SQLite server.

## Server
    cd server
    pip install -r requirements.txt
    python app.py
Listing page: http://localhost:5000/ . API: GET and POST /api/reports

For the demo, host it online (e.g. PythonAnywhere) or run it on a laptop on the same Wi-Fi as the phone.

## Android
1. Open the `android` folder in Android Studio.
2. Add to `android/local.properties` (never commit this file):

       MAPS_API_KEY=your_key
       SERVER_URL=http://YOUR_SERVER_ADDRESS:5000

   The default SERVER_URL reaches your computer from the emulator.
3. Enable "Maps SDK for Android" for the key, then Run.
4. APK: Build > Build APK(s).