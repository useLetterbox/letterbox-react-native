# Letterbox for Expo and React Native

Support chat inside your app. People write to you from your app, and the chats land in your [Letterbox](https://www.useletterbox.com) inbox next to your email and live chat.

The chat is native on both phones: SwiftUI on iOS and Material 3 on Android. You can give it your app's colors, font and logo.

Full guide: [useletterbox.com/docs/guides/in-app-chat](https://www.useletterbox.com/docs/guides/in-app-chat)

## What you need

- Expo SDK 54 or newer, in a [development build](https://docs.expo.dev/develop/development-builds/introduction/). The chat is native code, so it doesn't run in Expo Go.
- iOS 16 or newer (if your app targets an older iOS, raise it with the `expo-build-properties` plugin), and Android 7 (API 24) or newer.
- Your app key, from Settings > Live chat > Mobile app in Letterbox.

## Install

```bash
npx expo install @useletterbox/react-native
npx expo prebuild
```

If you write your native projects by hand instead of with prebuild, run `pod install` in `ios/` afterwards.

## Show the chat

```tsx
import Letterbox from "@useletterbox/react-native";

// Once, when your app starts. Nothing is sent until someone opens the chat.
Letterbox.configure("YOUR_APP_KEY");

export function HelpButton() {
  return <Button title="Help" onPress={() => Letterbox.show()} />;
}
```

Use any button you like, anywhere in your app: a row in Settings, a toolbar icon, a menu item, with your own text and look. Letterbox draws no button of its own. `show()` opens straight into the person's latest chat with its full history, or a new chat with your greeting if they haven't written before. Their earlier chats are a tap away at the top of the chat.

## Your signed-in users

```ts
Letterbox.identify({ id: user.id, name: user.name, email: user.email, hash: user.letterboxHash });
Letterbox.setAttributes({ plan: "Pro", seats: 5 });

// When they sign out
Letterbox.logout();

// When they delete their account: their chats are deleted too
await Letterbox.deleteData();
```

`hash` is an HMAC-SHA256 of the user's id made with your identity secret. Make it on your server, never in the app. With a valid hash, a person's chats follow them to a new phone. An id without one never opens anyone's past chats.

## Your look

```ts
Letterbox.configure("YOUR_APP_KEY", {
  theme: {
    accentColor: "#d44f24",
    accentColorDark: "#ff946b",
    fontFamily: "Inter-Regular",
    logo: "logo",
    bubbles: "tails",
  },
});
```

Anything you leave out follows Settings > Live chat > Mobile app.
- `fontFamily` names a font built into your app with the `expo-font` config plugin: its PostScript name on iOS, its file name on Android.
- `logo` names an image in your app's asset catalog (iOS) or drawables (Android).

Call `Letterbox.setTheme(...)` when your app's theme changes. An open chat follows it.

## Unread badge

```tsx
const [unread, setUnread] = useState(Letterbox.getUnreadCount());
useEffect(() => {
  const subscription = Letterbox.addUnreadListener(setUnread);
  return () => subscription.remove();
}, []);
```

## Notifications

Pass the phone's push token, from `expo-notifications`:

```ts
import * as Notifications from "expo-notifications";

// Delivered by Expo's push service:
const { data } = await Notifications.getExpoPushTokenAsync({ projectId });
Letterbox.setPushToken(data);

// Or delivered by Letterbox straight to Apple and Google, with the APNs key
// and Firebase account you add in Settings > Live chat > Mobile app:
// const { data } = await Notifications.getDevicePushTokenAsync();
```

Open the chat when someone taps a Letterbox alert:

```ts
Notifications.addNotificationResponseReceivedListener((response) => {
  Letterbox.handleNotification(response.notification.request.content.data);
});
```

The chat only asks for notification permission after someone has written, and only if your app has passed a push token. Turn that off with `askForNotifications: false` if your app asks on its own.

## App store rules

The chat follows Apple's and Google's rules for chat and AI features:
- People can report an AI answer.
- AI answers start only after the person agrees.
- People can always ask for a person instead.
- `deleteData()` handles account deletion.

The SDK ships Apple's privacy manifest. The guide lists what to put in your App Store privacy details and Google Play's data safety form.

## License

Free to use in your own apps, paid or free, with your Letterbox account. It isn't open source: you can't use it with other services, share or resell it on its own, or build a competing product from it. See [LICENSE](LICENSE).
