const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');
const { describe, it, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');

const PROJECT_ID = process.env.GCP_PROJECT || 'demo-no-project';
const ALICE = 'alice_uid_001';
const BOB = 'bob_uid_002';

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085'
).split(':');
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

before(async () => {
  const rules = fs.readFileSync('./firestore.rules', 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

describe('RAHUL AI Firestore Security Rules', () => {
  it('denies unauthenticated access to user profiles and subcollections', async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    const past = new Date(Date.now() - 2000);
    await assertFails(anonDb.collection('users').doc(ALICE).get());
    await assertFails(anonDb.collection('users').get());
    await assertFails(anonDb.collection('users').doc(ALICE).collection('conversations').get());
    await assertFails(
      anonDb.collection('users').doc(ALICE).collection('memories').doc('mem-1').set({
        userId: ALICE,
        title: 'Test',
        content: 'Unauthorized',
        category: 'general',
        createdAt: past,
        updatedAt: past,
      })
    );
  });

  it('allows owner to create, read, and update user profile preferences while blocking cross-user access and api keys', async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
    const bobDb = testEnv.authenticatedContext(BOB).firestore();
    const created = new Date(Date.now() - 10000);
    const updated = new Date(Date.now() - 1000);

    await assertSucceeds(
      aliceDb.collection('users').doc(ALICE).set({
        userId: ALICE,
        displayName: 'Alice',
        email: 'alice@example.com',
        preferredLanguage: 'bn',
        personalityMode: 'NATURAL',
        cosmicTheme: 'COSMIC_ROSE',
        voiceName: 'Aoede (Warm Human)',
        speechRate: 1.0,
        speechPitch: 1.0,
        useNeuralVoice: true,
        continuousVoiceMode: true,
        proactiveAutoTalkEnabled: true,
        proactiveIntervalSeconds: 45,
        autonomousPhoneActionsEnabled: true,
        isAutoVoiceEnabled: true,
        createdAt: created,
        updatedAt: created,
      })
    );

    await assertSucceeds(aliceDb.collection('users').doc(ALICE).get());
    await assertFails(aliceDb.collection('users').get());
    await assertFails(bobDb.collection('users').doc(ALICE).get());

    await assertSucceeds(
      aliceDb.collection('users').doc(ALICE).update({
        preferredLanguage: 'en',
        speechRate: 1.2,
        updatedAt: updated,
      })
    );

    // Reject storing API keys or extra fields in Firestore
    await assertFails(
      aliceDb.collection('users').doc(ALICE).update({
        geminiApiKey: 'AIzaSySecretKey',
        updatedAt: updated,
      })
    );

    // Reject immutable userId mutation
    await assertFails(
      aliceDb.collection('users').doc(ALICE).update({
        userId: BOB,
        updatedAt: updated,
      })
    );

    // Reject future timestamp
    await assertFails(
      aliceDb.collection('users').doc(ALICE).update({
        speechRate: 1.1,
        updatedAt: new Date(Date.now() + 60000),
      })
    );
  });

  it('rejects @DocumentId "id" field, invalid language, and oversized strings', async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
    const nowPast = new Date(Date.now() - 2000);

    await assertFails(
      aliceDb.collection('users').doc(ALICE).collection('conversations').doc('conv-1').set({
        id: 'conv-1',
        userId: ALICE,
        title: 'Should Fail',
        languageCode: 'auto',
        createdAt: nowPast,
        updatedAt: nowPast,
      })
    );

    await assertFails(
      aliceDb.collection('users').doc(ALICE).set({
        userId: ALICE,
        preferredLanguage: 'invalid',
        createdAt: nowPast,
        updatedAt: nowPast,
      })
    );

    await assertFails(
      aliceDb.collection('users').doc(ALICE).collection('memories').doc('mem-big').set({
        userId: ALICE,
        title: 'x'.repeat(201),
        content: 'Valid content',
        category: 'general',
        createdAt: nowPast,
        updatedAt: nowPast,
      })
    );
  });

  it('supports owner conversation CRUD, ordered list queries, and blocks cross-user reads/writes', async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
    const bobDb = testEnv.authenticatedContext(BOB).firestore();
    const created = new Date(Date.now() - 10000);
    const updated = new Date(Date.now() - 1000);

    await assertSucceeds(
      aliceDb.collection('users').doc(ALICE).collection('conversations').doc('conv-1').set({
        userId: ALICE,
        title: 'New Conversation',
        languageCode: 'bn',
        createdAt: created,
        updatedAt: created,
      })
    );

    await assertSucceeds(
      aliceDb
        .collection('users')
        .doc(ALICE)
        .collection('conversations')
        .orderBy('updatedAt', 'desc')
        .get()
    );

    await assertSucceeds(
      aliceDb.collection('users').doc(ALICE).collection('conversations').doc('conv-1').update({
        title: 'Updated Title',
        updatedAt: updated,
      })
    );

    // Reject createdAt mutation
    await assertFails(
      aliceDb.collection('users').doc(ALICE).collection('conversations').doc('conv-1').update({
        createdAt: updated,
        title: 'Tamper CreatedAt',
        updatedAt: updated,
      })
    );

    await assertFails(bobDb.collection('users').doc(ALICE).collection('conversations').get());
    await assertFails(
      bobDb.collection('users').doc(ALICE).collection('conversations').doc('conv-1').delete()
    );
    await assertSucceeds(
      aliceDb.collection('users').doc(ALICE).collection('conversations').doc('conv-1').delete()
    );
  });

  it('enforces append-only chat messages with valid roles and ownership', async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
    const bobDb = testEnv.authenticatedContext(BOB).firestore();
    const created = new Date(Date.now() - 5000);

    const msgRef = aliceDb
      .collection('users')
      .doc(ALICE)
      .collection('conversations')
      .doc('conv-1')
      .collection('messages')
      .doc('msg-1');

    await assertSucceeds(
      msgRef.set({
        userId: ALICE,
        conversationId: 'conv-1',
        role: 'user',
        content: 'Hello Rahul AI!',
        isWebSearchUsed: false,
        createdAt: created,
      })
    );

    await assertSucceeds(
      aliceDb
        .collection('users')
        .doc(ALICE)
        .collection('conversations')
        .doc('conv-1')
        .collection('messages')
        .orderBy('createdAt', 'asc')
        .get()
    );

    // Invalid role denied
    await assertFails(
      aliceDb
        .collection('users')
        .doc(ALICE)
        .collection('conversations')
        .doc('conv-1')
        .collection('messages')
        .doc('msg-bad')
        .set({
          userId: ALICE,
          conversationId: 'conv-1',
          role: 'system',
          content: 'Sneaky',
          isWebSearchUsed: false,
          createdAt: created,
        })
    );

    // Message update denied (immutable)
    await assertFails(msgRef.update({ content: 'Edited' }));

    // Cross-user read denied
    await assertFails(
      bobDb
        .collection('users')
        .doc(ALICE)
        .collection('conversations')
        .doc('conv-1')
        .collection('messages')
        .doc('msg-1')
        .get()
    );

    // Owner delete allowed
    await assertSucceeds(msgRef.delete());
  });

  it('validates memories and reminders CRUD including isCompleted boolean toggle', async () => {
    const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
    const bobDb = testEnv.authenticatedContext(BOB).firestore();
    const created = new Date(Date.now() - 10000);
    const updated = new Date(Date.now() - 1000);

    const memRef = aliceDb.collection('users').doc(ALICE).collection('memories').doc('mem-1');
    await assertSucceeds(
      memRef.set({
        userId: ALICE,
        title: 'Coffee',
        content: 'Likes black coffee',
        category: 'general',
        createdAt: created,
        updatedAt: created,
      })
    );
    await assertSucceeds(
      aliceDb.collection('users').doc(ALICE).collection('memories').orderBy('updatedAt', 'desc').get()
    );
    await assertFails(bobDb.collection('users').doc(ALICE).collection('memories').get());
    await assertSucceeds(memRef.delete());

    const remRef = aliceDb.collection('users').doc(ALICE).collection('reminders').doc('rem-1');
    await assertSucceeds(
      remRef.set({
        userId: ALICE,
        title: 'Drink water',
        timeLabel: '5:00 PM',
        description: 'Hydration check',
        isCompleted: false,
        createdAt: created,
        updatedAt: created,
      })
    );

    await assertSucceeds(
      remRef.update({
        isCompleted: true,
        updatedAt: updated,
      })
    );

    await assertFails(
      remRef.update({
        isCompleted: 'yes',
        updatedAt: updated,
      })
    );

    await assertSucceeds(remRef.delete());
  });
});
