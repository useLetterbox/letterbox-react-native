# Changelog

## 1.2.2

- On your free trial, "Powered by Letterbox" shows the small Letterbox icon, and the chat screen shows it under the message field too. It disappears once you're on a paid plan.

## 1.2.1

- The home screen's "Send us a message" card shows just "We're away right now" when your team is away, without the away message under it.
- The Android package is versioned 1.2.1 too.

## 1.2.0

- `show()` opens a home screen: your brand, a "Send us a message" card, the person's recent chats and a "See all" list. "Send us a message" goes straight into a simple chat with your company name at the top.
- Teammates without a photo get a drawn portrait instead of an empty circle.
- Review requests: when your team asks for a review from the inbox, the chat shows a card with your app's icon and a button that opens your app's store page. Apple's write-a-review page on iOS, your Google Play listing on Android.
- `removeAttributes(keys)` removes details set with `setAttributes` that no longer apply.

## 1.1.0

- `show()` opens straight into the person's latest chat with its full history, or a new chat with your greeting if they haven't written before. Open it from any button you like, anywhere in your app: the SDK draws no button of its own.
- Earlier chats are a tap away, from a button at the top of the chat.
- Tapping a reply alert opens that chat.
- iOS: the chat uses your app's accent color while your Letterbox settings load.
- Android: alerts shown while your app is closed use the SDK's chat icon instead of your launcher icon.

## 1.0.0

- First release.
