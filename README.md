# DineNest Admin

Admin app for DineNest. Admins add, edit and delete food malls, rest rooms and EV stations.
The user app shows the changes live because both apps use the same Firestore database.

1. Register an Android app with package `com.dinenest.admin` in the DineNest Firebase project.
2. Put its `google-services.json` in `app/`.
3. Create an admin user in Firebase Authentication and add a document with that user's UID to the `admins` collection.
4. Publish `firebase/firestore.rules`.
5. Open this folder in Android Studio and run Build > Build APK(s).

See DineNest_Admin_App_Guide.pdf for the full steps.
