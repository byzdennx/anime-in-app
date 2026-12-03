import * as admin from "firebase-admin";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { onCall, HttpsError } from "firebase-functions/v2/https";

admin.initializeApp();

const DATABASE_ID = "ai-studio-android-animein-e9963581-5ef0-4478-b156-cbc1f812af89";
const db = admin.firestore();
db.settings({ databaseId: DATABASE_ID });

const BOOTSTRAP_ADMIN_EMAIL = "deandrisiburian@gmail.com";

async function assertAdmin(request: { auth?: { uid: string; token?: Record<string, unknown> } }): Promise<string> {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Masuk pakai Google dulu ya.");
  }
  const uid = request.auth.uid;
  const email = String(request.auth.token?.email ?? "");
  const emailVerified = Boolean(request.auth.token?.email_verified ?? false);
  const customAdmin = Boolean(request.auth.token?.admin ?? false);

  if (customAdmin || (email === BOOTSTRAP_ADMIN_EMAIL && emailVerified)) {
    return uid;
  }
  const adminDoc = await db.collection("admins").doc(uid).get();
  if (!adminDoc.exists) {
    throw new HttpsError("permission-denied", "Akses khusus admin Anime-in.");
  }
  return uid;
}

async function sendFcmToUser(
  uid: string,
  channel: "episode" | "anime" | "dm" | "system",
  title: string,
  body: string,
  deepLink?: string
) {
  const privDoc = await db.collection("users").doc(uid).collection("private").doc("account").get();
  const fcmToken = privDoc.get("fcmToken") as string | undefined;

  const notifRef = db.collection("notifications").doc(uid).collection("items").doc();
  const now = admin.firestore.FieldValue.serverTimestamp();
  await notifRef.set({
    userId: uid,
    channel,
    title: title.slice(0, 120),
    body: body.slice(0, 400),
    ...(deepLink ? { deepLink } : {}),
    read: false,
    createdAt: now,
    updatedAt: now,
  });

  if (fcmToken) {
    await admin.messaging().send({
      token: fcmToken,
      notification: { title, body },
      data: {
        channel,
        ...(deepLink ? { deepLink } : {}),
      },
      android: {
        notification: {
          channelId: `animein_${channel}`,
        },
      },
    }).catch(() => undefined);
  }
}

/**
 * 1. onFollow: Cek mutual follow, buat thread DM otomatis jika saling follow, kirim notifikasi.
 */
export const onFollow = onDocumentCreated(
  { document: "follows/{followId}", database: DATABASE_ID },
  async (event) => {
    const data = event.data?.data();
    if (!data) return;

    const followerUid = String(data.followerUid || "");
    const followingUid = String(data.followingUid || "");
    const followerName = String(data.followerName || "Penonton");
    const followingName = String(data.followingName || "Penonton");
    if (!followerUid || !followingUid || followerUid === followingUid) return;

    const reverseId = `${followingUid}_${followerUid}`;
    const reverseSnap = await db.collection("follows").doc(reverseId).get();
    if (!reverseSnap.exists) {
      await sendFcmToUser(
        followingUid,
        "system",
        "Pengikut baru",
        `${followerName} mulai mengikutimu.`,
        `animein://profile/${followerUid}`
      );
      return;
    }

    const members = [followerUid, followingUid].sort();
    const threadId = `${members[0]}_${members[1]}`;
    const threadRef = db.collection("dmThreads").doc(threadId);
    const existing = await threadRef.get();
    if (!existing.exists) {
      const now = admin.firestore.FieldValue.serverTimestamp();
      await threadRef.set({
        memberUids: members,
        memberNames: {
          [followerUid]: followerName,
          [followingUid]: followingName,
        },
        lastMessage: "Saling follow terhubung — mulai ngobrol!",
        mutedBy: [],
        typingUids: [],
        readBy: [],
        createdAt: now,
        updatedAt: now,
      });
    }

    await sendFcmToUser(
      followingUid,
      "dm",
      "Saling Follow!",
      `Kamu dan ${followerName} sekarang bisa kirim DM.`,
      `animein://dm/${threadId}`
    );
  }
);

/**
 * 2. onDmCreate: Kirim FCM ke penerima DM (kecuali user mutedPrivate = true atau thread dimute).
 */
export const onDmCreate = onDocumentCreated(
  { document: "dmThreads/{threadId}/messages/{msgId}", database: DATABASE_ID },
  async (event) => {
    const msg = event.data?.data();
    if (!msg) return;
    const threadId = event.params.threadId;
    const senderUid = String(msg.senderUid || "");
    const senderName = String(msg.senderName || "Teman");
    const text = String(msg.text || "");
    const members = (msg.memberUids as string[]) || [];
    const recipientUid = members.find((u) => u !== senderUid);
    if (!recipientUid) return;

    const [threadSnap, recipientSnap] = await Promise.all([
      db.collection("dmThreads").doc(threadId).get(),
      db.collection("users").doc(recipientUid).get(),
    ]);

    const mutedPrivate = Boolean(recipientSnap.get("mutedPrivate") ?? false);
    const mutedBy = (threadSnap.get("mutedBy") as string[]) || [];
    if (mutedPrivate || mutedBy.includes(recipientUid)) return;

    await sendFcmToUser(
      recipientUid,
      "dm",
      `DM dari ${senderName}`,
      text.slice(0, 120),
      `animein://dm/${threadId}`
    );
  }
);

/**
 * 3. onChatMessageCreate: Anti-spam >20 pesan/menit -> auto mute 1 jam.
 */
export const onChatMessageCreate = onDocumentCreated(
  { document: "publicChat/{msgId}", database: DATABASE_ID },
  async (event) => {
    const msg = event.data?.data();
    if (!msg) return;
    const authorUid = String(msg.authorUid || "");
    if (!authorUid) return;

    const oneMinAgo = admin.firestore.Timestamp.fromMillis(Date.now() - 60_000);
    const recentSnap = await db.collection("publicChat")
      .where("authorUid", "==", authorUid)
      .where("createdAt", ">=", oneMinAgo)
      .get();

    if (recentSnap.size > 20) {
      const muteUntilMs = Date.now() + 60 * 60 * 1000;
      await db.collection("users").doc(authorUid).update({
        mutedUntilMs,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      await event.data?.ref.update({
        hidden: true,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
    }
  }
);

/**
 * 4. onReportCreate: Auto-hide pesan global chat bila mendapat >= 3 report unik.
 */
export const onReportCreate = onDocumentCreated(
  { document: "reports/{id}", database: DATABASE_ID },
  async (event) => {
    const report = event.data?.data();
    if (!report || report.targetType !== "chat") return;
    const msgId = String(report.targetId || "");
    if (!msgId) return;

    const reportsSnap = await db.collection("reports")
      .where("targetType", "==", "chat")
      .where("targetId", "==", msgId)
      .get();

    const uniqueReporters = new Set(reportsSnap.docs.map((d) => String(d.get("reporterUid") || "")));
    const count = uniqueReporters.size;
    await db.collection("publicChat").doc(msgId).update({
      reportCount: count,
      hidden: count >= 3,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    }).catch(() => undefined);
  }
);

/**
 * 5. onEpisodeUpdate: Fan-out notifikasi saat animeUpdates mendeteksi episode baru.
 */
export const onEpisodeUpdate = onDocumentCreated(
  { document: "animeUpdates/{uid}/events/{eventId}", database: DATABASE_ID },
  async (event) => {
    const data = event.data?.data();
    if (!data) return;
    const uid = event.params.uid;
    const animeTitle = String(data.title || "Anime Favorit");
    const episodeLabel = String(data.episodeLabel || "Episode Baru");
    const slug = String(data.slug || "");
    const source = String(data.source || "SAMEHADAKU");

    await sendFcmToUser(
      uid,
      "episode",
      `Episode baru: ${animeTitle}`,
      `${episodeLabel} sudah tayang sekarang.`,
      slug ? `animein://anime/${source}/${slug}` : undefined
    );
  }
);

/**
 * 6. verifyAge callable: Validasi tanggal lahir & set verifiedAge di profil user.
 */
export const verifyAge = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Masuk pakai Google dulu ya.");
  }
  const birthDateIso = String(request.data?.birthDateIso || "").trim();
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(birthDateIso);
  if (!match) {
    throw new HttpsError("invalid-argument", "Format tanggal lahir harus YYYY-MM-DD.");
  }
  const birthYear = Number(match[1]);
  const birthMonth = Number(match[2]) - 1;
  const birthDay = Number(match[3]);
  const birthDate = new Date(Date.UTC(birthYear, birthMonth, birthDay));
  const now = new Date();
  let age = now.getUTCFullYear() - birthDate.getUTCFullYear();
  const mDiff = now.getUTCMonth() - birthDate.getUTCMonth();
  if (mDiff < 0 || (mDiff === 0 && now.getUTCDate() < birthDate.getUTCDate())) {
    age--;
  }
  const verifiedAge = age >= 17;
  const uid = request.auth.uid;
  const ts = admin.firestore.FieldValue.serverTimestamp();

  await db.collection("users").doc(uid).update({
    verifiedAge,
    updatedAt: ts,
  });
  await db.collection("users").doc(uid).collection("private").doc("account").set({
    userId: uid,
    birthDateIso,
    updatedAt: ts,
  }, { merge: true });

  return { verifiedAge, age };
});

/**
 * 7. syncWatchStats callable: Sinkronisasi streak & xp/rank user dengan aman di server.
 */
export const syncWatchStats = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Login diperlukan.");
  }
  const uid = request.auth.uid;
  const streakDays = Math.max(0, Math.min(100000, Number(request.data?.streakDays ?? 0)));
  const bestStreak = Math.max(streakDays, Math.min(100000, Number(request.data?.bestStreak ?? 0)));
  const xp = Math.max(0, Math.min(100000000, Number(request.data?.xp ?? 0)));
  const rankTitle = String(request.data?.rankTitle ?? "Murid").slice(0, 40);
  const rankLevel = Math.max(0, Math.min(10, Number(request.data?.rankLevel ?? 0)));

  await db.collection("users").doc(uid).update({
    streakDays,
    bestStreak,
    xp,
    rankTitle,
    rankLevel,
    updatedAt: admin.firestore.FieldValue.serverTimestamp(),
  });
  return { ok: true };
});

/**
 * 8. adminAction callable: Aksi moderasi & konfigurasi admin dengan audit log permanen.
 */
export const adminAction = onCall(async (request) => {
  const actorUid = await assertAdmin(request);
  const action = String(request.data?.action || "");
  const payload = (request.data?.payload || {}) as Record<string, unknown>;
  const ts = admin.firestore.FieldValue.serverTimestamp();

  let targetPath = "system";
  let detail = action;

  switch (action) {
    case "SET_USER_ROLE": {
      const targetUid = String(payload.targetUid || "");
      const role = payload.role === "admin" ? "admin" : "user";
      targetPath = `users/${targetUid}`;
      await db.collection("users").doc(targetUid).update({ role, updatedAt: ts });
      if (role === "admin") {
        await db.collection("admins").doc(targetUid).set({ role: "admin", updatedAt: ts });
      } else {
        await db.collection("admins").doc(targetUid).delete();
      }
      detail = `Set role=${role} for ${targetUid}`;
      break;
    }
    case "MUTE_USER": {
      const targetUid = String(payload.targetUid || "");
      const minutes = Math.max(0, Number(payload.minutes ?? 60));
      const mutedUntilMs = minutes > 0 ? Date.now() + minutes * 60_000 : 0;
      targetPath = `users/${targetUid}`;
      await db.collection("users").doc(targetUid).update({ mutedUntilMs, updatedAt: ts });
      detail = `Muted ${targetUid} for ${minutes}m`;
      break;
    }
    case "DELETE_CHAT_MESSAGE": {
      const msgId = String(payload.msgId || "");
      targetPath = `publicChat/${msgId}`;
      await db.collection("publicChat").doc(msgId).delete();
      detail = `Deleted publicChat/${msgId}`;
      break;
    }
    case "RESOLVE_REPORT": {
      const reportId = String(payload.reportId || "");
      const status = String(payload.status || "resolved");
      targetPath = `reports/${reportId}`;
      await db.collection("reports").doc(reportId).update({ status, updatedAt: ts });
      detail = `Marked report ${reportId} as ${status}`;
      break;
    }
    case "PUBLISH_CHANGELOG": {
      const versionName = String(payload.versionName || "2.0.0");
      const versionCode = Number(payload.versionCode || 5);
      const title = String(payload.title || "Pembaruan");
      const notes = String(payload.notes || "");
      const docId = `v${versionCode}`;
      targetPath = `changelog/${docId}`;
      await db.collection("changelog").doc(docId).set({
        versionName,
        versionCode,
        title,
        notes,
        published: true,
        createdAt: ts,
        updatedAt: ts,
      });
      detail = `Published changelog ${versionName} (${versionCode})`;
      break;
    }
    default:
      throw new HttpsError("invalid-argument", `Action tidak dikenal: ${action}`);
  }

  await db.collection("adminAudit").add({
    actorUid,
    action,
    targetPath,
    detail,
    createdAt: ts,
  });

  return { ok: true, action, targetPath };
});
