import { type EventSubscription, NativeModule, requireNativeModule } from "expo-modules-core";

/**
 * Your app's look for the chat. Anything you leave out follows Settings >
 * In-app chat in Letterbox.
 */
export type LetterboxTheme = {
  /** Their messages, buttons and links: "#d44f24". */
  accentColor?: string;
  /** The accent color in dark mode. Left out, `accentColor` is used. */
  accentColorDark?: string;
  /** Text on the accent color. Left out, white or near-black, whichever reads better. */
  onAccentColor?: string;
  onAccentColorDark?: string;
  /** The team's message bubbles. */
  teamBubbleColor?: string;
  teamBubbleColorDark?: string;
  /** Text in the team's bubbles. */
  teamTextColor?: string;
  teamTextColorDark?: string;
  /** Behind the messages and the chat's first screen. */
  backgroundColor?: string;
  backgroundColorDark?: string;
  /**
   * A font built into your app (with the expo-font config plugin): its
   * PostScript name on iOS, its file name without the extension on Android.
   */
  fontFamily?: string;
  /** Your logo: the name of an image in your app (asset catalog on iOS, drawable on Android). */
  logo?: string;
  /** "tails" (the phone's own style: tails on iOS, grouped corners on Android) or "rounded". */
  bubbles?: "tails" | "rounded";
  appearance?: "system" | "light" | "dark";
};

export type LetterboxOptions = {
  /** Where Letterbox is (only change this for testing). */
  baseUrl?: string;
  /** The chat's language ("de", "fr", ...). Default: the phone's. */
  locale?: string;
  /** Offer to turn on notifications in the chat, after they write (never at launch). Default true. */
  askForNotifications?: boolean;
  /** iOS: keep the app icon's badge at the number of unread replies. Default true. */
  manageBadge?: boolean;
  theme?: LetterboxTheme;
};

export type LetterboxIdentity = {
  id: string;
  /** HMAC-SHA256 of `id` with your identity secret, made on your server. */
  hash?: string;
  name?: string;
  email?: string;
};

type Events = {
  onUnreadChange(event: { count: number }): void;
};

declare class LetterboxNativeModule extends NativeModule<Events> {
  configure(appKey: string, options: LetterboxOptions): void;
  identify(identity: LetterboxIdentity): void;
  setAttributes(attributes: Record<string, string | number | boolean>): void;
  removeAttributes(keys: string[]): void;
  setLabels(labels: string[]): void;
  show(conversationId: string | null): void;
  setTheme(theme: LetterboxTheme): void;
  getUnreadCount(): number;
  setPushToken(token: string): void;
  logout(): void;
  deleteData(): Promise<void>;
}

const native = requireNativeModule<LetterboxNativeModule>("Letterbox");

/** Sets Letterbox up. Call once, when your app starts. Nothing is sent until the chat is opened. */
export function configure(appKey: string, options: LetterboxOptions = {}): void {
  native.configure(appKey, options);
}

/** Your signed-in user, so your team knows who they're talking to. */
export function identify(identity: LetterboxIdentity): void {
  native.identify(identity);
}

/** Details your team sees next to the chat (plan, account id, ...). */
export function setAttributes(attributes: Record<string, string | number | boolean>): void {
  native.setAttributes(attributes);
}

/** Removes details set with setAttributes that no longer apply, such as a plan they've left. */
export function removeAttributes(keys: string[]): void {
  native.removeAttributes(keys);
}

/** Labels on this person's chats (if "Let your website label chats" is on). */
export function setLabels(labels: string[]): void {
  native.setLabels(labels);
}

/** Opens the chat over your app, at a chat if you pass one. */
export function show(conversationId?: string): void {
  native.show(conversationId ?? null);
}

/** Changes the chat's look (when your app's theme changes, say). An open chat follows. */
export function setTheme(theme: LetterboxTheme): void {
  native.setTheme(theme);
}

/** Unread replies, for a badge on your Help button. */
export function getUnreadCount(): number {
  return native.getUnreadCount();
}

/** Called when the number of unread replies changes. */
export function addUnreadListener(listener: (count: number) => void): EventSubscription {
  return native.addListener("onUnreadChange", (event) => listener(event.count));
}

/**
 * Where this phone's alerts go: the device token (from expo-notifications'
 * `getDevicePushTokenAsync`) or an Expo push token.
 */
export function setPushToken(token: string): void {
  native.setPushToken(token);
}

/** The chat a Letterbox alert is about (from a notification's `data`), or null. */
export function conversationIdFromNotification(data: Record<string, unknown> | null | undefined): string | null {
  if (!data) return null;
  const letterbox = data.letterbox;
  if (letterbox && typeof letterbox === "object") {
    const id = (letterbox as Record<string, unknown>).conversationId;
    if (typeof id === "string" && id) return id;
  }
  if (letterbox !== undefined && typeof data.conversationId === "string" && data.conversationId) {
    return data.conversationId;
  }
  return null;
}

/** Whether a notification is a Letterbox alert. */
export function isLetterboxNotification(data: Record<string, unknown> | null | undefined): boolean {
  return conversationIdFromNotification(data) !== null;
}

/** Opens the chat when someone taps a Letterbox alert; false for your own alerts. */
export function handleNotification(data: Record<string, unknown> | null | undefined): boolean {
  const id = conversationIdFromNotification(data);
  if (!id) return false;
  show(id);
  return true;
}

/** When they sign out: this phone stops getting their alerts, and the next person starts fresh. */
export function logout(): void {
  native.logout();
}

/** When they delete their account: their chats, files, sessions and phones are deleted for good. */
export function deleteData(): Promise<void> {
  return native.deleteData();
}

const Letterbox = {
  configure,
  identify,
  setAttributes,
  removeAttributes,
  setLabels,
  show,
  setTheme,
  getUnreadCount,
  addUnreadListener,
  setPushToken,
  conversationIdFromNotification,
  isLetterboxNotification,
  handleNotification,
  logout,
  deleteData,
};

export default Letterbox;
