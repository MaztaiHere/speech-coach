# SpeechCoach

SpeechCoach is an AI-powered Android application designed to help you elevate your public speaking skills. By combining real-time speech analytics, hand gesture recognition, and generative AI feedback, SpeechCoach serves as your personal communication trainer—right in the palm of your hand.

---

## Key Features

- **Real-Time Speech-to-Text**: Stream live audio via WebSockets to the **Deepgram Nova-2 API** for fast and highly accurate transcripts.
- **Filler Word Tracking**: Automatically detect and count distracting filler words (e.g., *um*, *uh*, *like*, *so*, *you know*) as you speak.
- **Body Language & Gesture Analysis**: Utilizes **Google MediaPipe Tasks Vision** via CameraX to track hand landmarks and classify gestures (such as *Open Hands*, *Closed Fists*, and *Pointing*).
- **AI-Powered Coaching Reports**: Leverages **Google Gemini 2.5 Flash** to provide a concise, 3-bullet feedback report (covering Pace & Fluency, Body Language, and Clarity) along with a performance rating out of 5 stars.
- **Smart Overlays**: Displays real-time location data (using Fused Location Provider and Geocoder) and current date-time directly on the recording interface.
- **Detailed Session Analytics**: Review your performance with a tabbed interface (ViewPager2) containing session statistics, transcripts, and AI reports.
- **Local & Cloud Sync**: Persists speech sessions locally using **Room Database** and supports synchronization (Firebase Authentication + Firestore helper references).
- **Dark Mode Support**: Persisted dark theme configuration for comfortable low-light usage.

---

## App Walkthrough

| Welcome & Access | Navigation | Active Coaching |
| :---: | :---: | :---: |
| **Login** & **Sign Up** | **Main Dashboard** | **Real-Time Recording** |
| <img src="images/login.png" alt="Login Screen" width="220"/> <br/> <img src="images/sign%20up.png" alt="Sign Up Screen" width="220"/> | <img src="images/dashboard.png" alt="Dashboard" width="220"/> | <img src="images/recording%20UI.png" alt="Recording UI" width="220"/> |

| Performance Analytics | Setup |
| :---: | :---: |
| **Stats Overview**, **AI Feedback** & **Transcript** | **Configuration Settings** |
| <img src="images/summary.png" alt="Stats Summary" width="220"/> <br/> <img src="images/analysis%20page.png" alt="AI Feedback Report" width="220"/> <br/> <img src="images/transcript.png" alt="Transcript Tab" width="220"/> | <img src="images/settings.png" alt="Settings Screen" width="220"/> |

---

## Tech Stack & Architecture

SpeechCoach follows standard Android architecture guidelines using a robust mix of native libraries and modern cloud APIs:

- **Language**: 100% Java (compatible with modern Android Gradle setups)
- **UI Framework**: Native XML layouts with Material Components, ViewPager2, and custom Spannables for highlighting filler words.
- **Camera Integration**: Android CameraX (Core, Camera2, Lifecycle, and View).
- **Machine Learning**: 
  - **MediaPipe Tasks Vision** (`hand_landmarker.task`) for real-time hand-landmark classification.
  - Custom heuristic classifier ([GestureHelper.java](app/src/main/java/com/example/speechcoach/GestureHelper.java)) mapping raw coordinates to *Open Hands*, *Closed Fist*, and *Pointing* states.
- **APIs & WebSockets**:
  - **Deepgram WebSocket API** ([DeepgramWebSocketClient.java](app/src/main/java/com/example/speechcoach/DeepgramWebSocketClient.java)) for continuous streaming PCM-16bit audio processing.
  - **Google Generative AI SDK** ([GeminiHelper.java](app/src/main/java/com/example/speechcoach/GeminiHelper.java)) using `gemini-2.5-flash` for the speech coaching analysis report.
- **Local Persistence**: **Room Database** ([AppDatabase.java](app/src/main/java/com/example/speechcoach/data/AppDatabase.java)) storing speech sessions, transcription, ratings, and detailed gesture metrics.
- **Authentication**: **Firebase Authentication** for account management.

---

## Directory Structure

```
SpeechCoach-EXTRA/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── assets/
│   │   │   │   └── hand_landmarker.task       # MediaPipe Hand Tracking Model
│   │   │   ├── java/com/example/speechcoach/
│   │   │   │   ├── data/                      # Room Database Entities, DAOs, SessionProvider
│   │   │   │   ├── ui/                        # Activities & Fragment views
│   │   │   │   ├── DeepgramWebSocketClient.java  # Deepgram Audio Stream Handler
│   │   │   │   ├── GeminiHelper.java          # Gemini API Integration
│   │   │   │   ├── GestureHelper.java         # MediaPipe Coordinate Mapping Logic
│   │   │   │   └── SpeechCoachApplication.java  # Global Settings Application Initializer
│   │   │   ├── res/                           # Layouts, Menus, Drawables, Styles
│   │   │   └── AndroidManifest.xml            # Permissions and Activity Declarations
│   │   └── build.gradle.kts
│   └── google-services.json                   # Firebase configurations (Required)
├── images/                                    # UI Screenshots and walkthrough images
└── build.gradle.kts                           # Root Gradle setup
```

---

## Getting Started

### Prerequisites
- Android Studio Koala / Ladybug or newer.
- Android Device or Emulator with API level 24 (Android 7.0) or higher, running a front-facing camera.
- A Deepgram API key (obtainable from [Deepgram Console](https://console.deepgram.com/)).
- A Gemini API key (obtainable from [Google AI Studio](https://aistudio.google.com/)).
- A Firebase project to obtain a `google-services.json` file.

### Setup Instructions

1. **Clone the Repository**:
   ```bash
   git clone <repository-url>
   cd SpeechCoach-EXTRA
   ```

2. **Add Firebase configuration**:
   - Create a project on the [Firebase Console](https://console.firebase.google.com/).
   - Add an Android App with the package name `com.example.speechcoach`.
   - Download the `google-services.json` configuration file and place it inside the `app/` directory: `SpeechCoach-EXTRA/app/google-services.json`.

3. **Open and Build the Project**:
   - Launch Android Studio and choose **Open**, then select the `SpeechCoach-EXTRA` root directory.
   - Wait for Gradle to sync.

4. **Run the App**:
   - Connect an Android device (via USB Debugging) or run an emulator.
   - Click the **Run** button (green play icon) in Android Studio.

5. **Configure API Keys**:
   - Upon launch, navigate to the **Settings** screen (accessible from the Dashboard via the Settings icon).
   - Enter your **Deepgram API Key** and **Gemini API Key**.
   - (Optional) Toggle Dark Mode or configure active body language trackers.
   - Click **Save API Keys & Settings**.

---

## How the Live Coach Works Under the Hood

```mermaid
graph TD
    A[Start Recording] --> B[Initialize CameraX & Mic]
    B --> C[MediaPipe Vision Pipeline]
    B --> D[Deepgram WebSocket Client]
    
    C -->|Hand Landmarks| E[Gesture Classifier]
    E -->|Open Hands / Closed Fist / Pointing| F[Local Session Aggregator]
    
    D -->|Real-Time Audio Stream| G[Deepgram Nova-2 API]
    G -->|Word/Filler Events| H[Spannable Text Display & Filler Counter]
    H --> F
    
    F -->|Stop Session| I[Save Room DB]
    I --> J[Compile Session Metrics]
    J --> K[Gemini 2.5 Flash API]
    K -->|Generate Report + 5-Star Rating| L[Analysis Screen ViewPager2]
```

1. **Input Streams**: Recording starts by spinning up **CameraX** to analyze preview frames and launching an `AudioRecord` thread.
2. **Gesture Classification**: The `HandLandmarker` scans each frame at standard intervals, passing normalized coordinates to the `GestureHelper`. It monitors whether fingers are curled towards the wrist or extended to classify hand configurations.
3. **Audio Transcribing**: Audio buffers (PCM 16-bit) are piped through a WebSocket stream directly to Deepgram's streaming servers. Transcript updates and filler occurrences are returned dynamically.
4. **Report Compilation**: When recording is stopped, metrics are totaled, saved to Room, and then pushed to Gemini. Gemini returns a tailored feedback report and parses a matching float value for the 5-star visual rating.

---

## License
This project is licensed under the MIT License. See the LICENSE file for details.
