# 📸 Press2Snap

**Capture your favorite moments!** ✨

Press2Snap is a self-service digital photobooth app for campus events. No more expensive vendor rentals. Organizers upload cute frames, students strike a pose, and everyone leaves with a photo strip on their phone. 🎀

> Final Project for **Mobile Application Development**

---

## How It Works

**For students 🎒**
1. Enter your name and pick the event
2. Type the event PIN
3. Choose 2, 4 or 6 photos and tick the consent box
4. Pick a frame you like
5. Smile through the 3-2-1 countdown 😁
6. Tap **Save Photos** and your photo strip goes straight to your gallery

**For organizers 🗂️**
1. Log in with email and password
2. Create an event and set its PIN
3. Upload transparent PNG frames for each photo layout
4. Switch events on and off whenever you want (tap to toggle, long press to delete)

---

## 🛠️ Built With

- **Java** and Android (min SDK 24)
- **CameraX** for the live camera preview and capture
- **Firebase Authentication** for organizer login
- **Cloud Firestore** for events, frames and organizer roles
- **Cloudinary** for hosting frame images

---

## 🚀 Run It Yourself

1. Clone the repo and open it in **Android Studio**
2. Create your own **Firebase** project, then enable **Authentication** (Email/Password) and **Firestore**
3. Replace `app/google-services.json` with your own file
4. Make an organizer account in Firebase Auth, then add a document in the `userRoles` collection:
   - Document ID: the user's UID
   - Field: `role` = `organizer`
5. Create an **unsigned upload preset** in Cloudinary, then set `CLOUD_NAME` and `UPLOAD_PRESET` in `FrameManagementActivity.java`
6. Hit **Run** on a real device with a camera 📱

---

## 🖼️ Frame Tips

- Frames must be **PNG** with transparent "windows" where the photos show through
- The canvas is **1080 x 1920 px**
- 2 and 4 photo layouts use two columns; the 6 photo layout uses a 2 x 3 grid

---

*Made with ♡ for your special moments*
