# Chat Translator Overlay

**Chat Translator** is an Android application that uses an accessibility service to read text from other apps and display real-time translations in an overlay window. It is designed to help users communicate across languages seamlessly without switching apps.

## Features

-   **Real-time Translation**: Automatically detects and translates text on the screen.
-   **Overlay Interface**: Displays translations in a non-intrusive overlay that floats over other applications.
-   **Accessibility Integration**: Leverages Android's Accessibility Service to retrieve text content from the screen.
-   **Permission Management**: easy-to-use interface for granting necessary permissions (Overlay and Accessibility).

## Tech Stack

-   **Language**: Kotlin
-   **UI Framework**: Jetpack Compose
-   **Architecture**: MVVM (implied)
-   **Android APIs**:
    -   AccessibilityService
    -   WindowManager (for overlays)

## Setup & Installation

1.  **Clone the repository**:
    ```bash
    git clone https://github.com/jackpk/Overlay.git
    ```
2.  **Open in Android Studio**:
    -   Launch Android Studio.
    -   Select "Open an existing Android Studio project".
    -   Navigate to the cloned directory and select it.
3.  **Build the project**:
    -   Wait for Gradle sync to complete.
    -   Click the "Run" button (green play icon) to build and install the app on your device or emulator.

## Usage

1.  **Launch the App**: Open "Chat Translator" from your app drawer.
2.  **Grant Permissions**:
    -   **Overlay Permission**: Tap "Grant Overlay Permission" and allow the app to draw over other apps.
    -   **Accessibility Service**: Tap "Enable Accessibility Service", find "Chat Translator" in the list, and enable it.
3.  **Start Translating**: Once both permissions are granted, the app is ready. Open any app containing English text, and the overlay will display the German translation (current default).

## License

[MIT License](LICENSE) (Assuming MIT, please verify)
