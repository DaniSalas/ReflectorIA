# Architectural Expansion: Data Indexing, Voice Wake-up, and Conversational Chat

This plan adds full system data indexing, persistent voice listening, and conversational voice/text chat capabilities to the ReflectorAI application.

## User Review Required

- **Privacy & Permissions:** To achieve full indexing (photos, contacts, messages), the app will require broad `All Files Access` and potentially `Accessibility Service` or `Content Provider` access. This requires user intervention in Settings.
- **Background Processes:** The app will implement a foreground service for persistent voice listening, which will show a persistent notification.

## Open Questions

- None at this stage.

## Proposed Changes

### Permissions & Security
- [MODIFY] [AndroidManifest.xml](file:///D:/Android/AndroidStudioProjects/ReflectorAI/app/src/main/AndroidManifest.xml) to include deep access permissions.
- [NEW] [PermissionsManager.kt](file:///D:/Android/AndroidStudioProjects/ReflectorAI/app/src/main/java/com/danielsalas/reflectorai/util/PermissionsManager.kt)

### Data Indexing
- [NEW] [DataIndexingService.kt](file:///D:/Android/AndroidStudioProjects/ReflectorAI/app/src/main/java/com/danielsalas/reflectorai/service/DataIndexingService.kt) (using WorkManager).

### Chat & Voice Interaction
- [NEW] [ConversationDatabase.kt](file:///D:/Android/AndroidStudioProjects/ReflectorAI/app/src/main/java/com/danielsalas/reflectorai/data/local/ConversationDatabase.kt) (Room integration).
- [NEW] [VoiceChatViewModel.kt](file:///D:/Android/AndroidStudioProjects/ReflectorAI/app/src/main/java/com/danielsalas/reflectorai/ui/chat/VoiceChatViewModel.kt).
- [MODIFY] [ChatScreen.kt](file:///D:/Android/AndroidStudioProjects/ReflectorAI/app/src/main/java/com/danielsalas/reflectorai/ui/chat/ChatScreen.kt) to display history.

## Verification Plan

### Automated Tests
- Unit tests for `DataIndexingService` parsing logic.
- Integration tests for Room database persistence.

### Manual Verification
- Deploy to device, grant all permissions in Settings, trigger voice wake-up, verify chat history persists across restarts.
