import { ApiClient } from './apiClient';

class AuthService {
  #api;

  constructor(api) {
    this.#api = api;
  }

  async signUp(request) {
    return (await this.#api.post('/auth/signup', request)).user;
  }

  async logIn(request) {
    return (await this.#api.post('/auth/login', request)).user;
  }

  async logOut() {
    await this.#api.post('/auth/logout');
  }

  async currentUser() {
    return (await this.#api.get('/auth/me')).user;
  }

  async updateProfile(request) {
    return (await this.#api.patch('/auth/me', request)).user;
  }

  async changePassword(request) {
    await this.#api.post('/auth/password', request);
  }
}

class ConversationService {
  #api;

  constructor(api) {
    this.#api = api;
  }

  async create() {
    return (await this.#api.post('/conversations', {})).conversation;
  }

  list(cursor) {
    return this.#api.get('/conversations', { cursor });
  }

  async get(conversationId) {
    return (await this.#api.get(`/conversations/${conversationId}`)).conversation;
  }

  async delete(conversationId) {
    await this.#api.delete(`/conversations/${conversationId}`);
  }

  messages(conversationId, cursor) {
    return this.#api.get(`/conversations/${conversationId}/messages`, { cursor });
  }

  send(conversationId, content) {
    return this.#api.post(`/conversations/${conversationId}/messages`, { content });
  }
}

class DraftService {
  #api;

  constructor(api) {
    this.#api = api;
  }

  async get(draftId) {
    return (await this.#api.get(`/drafts/${draftId}`)).draft;
  }

  versions(draftId, cursor) {
    return this.#api.get(`/drafts/${draftId}/versions`, { cursor });
  }

  async version(draftId, versionId) {
    return (await this.#api.get(`/drafts/${draftId}/versions/${versionId}`)).version;
  }

  async applyOperations(draftId, baseVersionId, operations) {
    return (await this.#api.post(`/drafts/${draftId}/versions`, { baseVersionId, operations })).draft;
  }

  async restore(draftId, baseVersionId, restoreVersionId) {
    return (await this.#api.post(`/drafts/${draftId}/versions`, { baseVersionId, restoreVersionId })).draft;
  }
}

class GoogleService {
  #api;

  constructor(api) {
    this.#api = api;
  }

  async status() {
    return (await this.#api.get('/integrations/google/status')).connection;
  }

  async disconnect() {
    await this.#api.delete('/integrations/google');
  }

  async publish(draftId, versionId) {
    return this.#api.post('/google-forms/publish', { draftId, versionId });
  }

  authorizationPath(returnTo) {
    return `/auth/google?returnTo=${encodeURIComponent(returnTo)}`;
  }
}

class SheetsService {
  #api;

  constructor(api) {
    this.#api = api;
  }

  execute(actionId, confirmDestructive) {
    return this.#api.post(`/sheets/actions/${actionId}/execute`, confirmDestructive ? { confirmDestructive } : {});
  }
}

export function createServices(api = new ApiClient()) {
  return {
    api,
    auth: new AuthService(api),
    conversations: new ConversationService(api),
    drafts: new DraftService(api),
    google: new GoogleService(api),
    sheets: new SheetsService(api),
  };
}
