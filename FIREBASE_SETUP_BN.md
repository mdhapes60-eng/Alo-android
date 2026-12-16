# ALO V9 Cloud Account Setup (Free Firebase Spark)

ALO V9 uses Firebase Authentication (email/password) and Cloud Firestore for account-based conversation backup.

1. Create a Firebase project on the Firebase Console using the free Spark plan.
2. In Authentication > Sign-in method, enable Email/Password.
3. In Project settings > General, copy the Web API Key and Project ID.
4. Create the default Cloud Firestore database.
5. Publish the repository's `firestore.rules` in Firestore > Rules.
6. In ALO Settings > Cloud Account Setup, enter the Web API Key and Project ID.
7. Create an account or sign in with a verified email address. Tap "ইমেইল যাচাই করেছি" after opening Firebase's verification email.

Each account can read and write only its own `aloUsers/{uid}/conversations` documents. Conversation memory is chunked into Firestore documents and retains up to 1,000 recent messages per account. The admin collection is restricted by Firestore rules to the verified admin email configured in the app.

Important:
- Do not put passwords, Firebase service-account JSON, or private server keys in source code.
- ALO stores only the Firebase refresh token and API key encrypted with Android Keystore; it never saves the account password.
- The app cannot create the Firebase project or publish Firestore rules automatically. The owner must complete this one-time console setup.
- Firestore free quotas and Firebase terms/limits apply; "free" is not unlimited.
- If the Firebase project is not configured, ALO keeps its crash-resistant on-device conversation backup and clearly reports that cloud sync is unavailable.
