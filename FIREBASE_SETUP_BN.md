# ALO V8 Firebase Gmail login setup (free Spark plan)

ALO V8 uses Firebase Authentication email/password only. Conversation history is intentionally stored locally on the phone; this version does not sync chat to Firestore.

## One-time Firebase setup

1. Open the Firebase Console and select your existing project (or create a project on the free Spark plan).
2. Open **Authentication → Sign-in method** and enable **Email/Password**.
3. Open **Project settings → General** and copy the **Web API Key**.
4. In ALO, open **Settings → Gmail Login Setup**, paste the Web API Key, and save it.
5. Open **Gmail Login & Local Chat**, create an account or sign in with the intended owner email.
6. Open the Firebase verification email and verify the address. Return to ALO and refresh the verification state.

The Project ID and Firestore database URL are not required by this V8 login implementation.

## Owner account and privacy

- The app recognises the configured owner account only when the signed-in email matches the owner email configured in the app and Firebase reports that the email is verified.
- Changing the visible profile name does not grant owner access.
- The Firebase API key and refresh token are encrypted with Android Keystore. The account password is not saved by ALO.
- Chat history is stored in app-private local storage. Clearing app data or uninstalling the app can remove local history.
- No Firebase service-account JSON, private server key, password, or verification answer belongs in the Android source code.

## Important limits

- Firebase Authentication setup and email verification must be completed in the Firebase Console/email app; ALO cannot create or verify the Firebase project on the user's behalf.
- Owner access is a client-side feature gate, not a server-side custom-claims authorization system. Do not use it as authorization for a public backend or private cloud data.
- If the Web API Key is not configured or the owner email is not verified, the account/login flow cannot complete.
- Firebase Spark has quotas and limits; free does not mean unlimited.
