export class ApiError extends Error {
  constructor(status, code, message, details) {
    super(message);
    this.status = status;
    this.code = code;
    this.details = details;
    this.name = 'ApiError';
  }
}

const FALLBACK_MESSAGE = 'Something went wrong. Please try again.';

export class ApiClient {
  #baseUrl;
  #sessionExpiredListeners = new Set();

  constructor(baseUrl = '') {
    this.#baseUrl = baseUrl;
  }

  onSessionExpired(listener) {
    this.#sessionExpiredListeners.add(listener);
    return () => this.#sessionExpiredListeners.delete(listener);
  }

  get(path, query = {}) {
    return this.#request('GET', `${path}${this.#queryString(query)}`);
  }

  post(path, body) {
    return this.#request('POST', path, body ?? {});
  }

  patch(path, body) {
    return this.#request('PATCH', path, body);
  }

  delete(path) {
    return this.#request('DELETE', path);
  }

  async #request(method, path, body) {
    const response = await this.#send(method, path, body);
    if (response.status === 204) {
      return undefined;
    }
    const payload = await this.#readJson(response);
    if (!response.ok) {
      throw this.#failure(response.status, payload);
    }
    return payload;
  }

  async #send(method, path, body) {
    try {
      return await fetch(`${this.#baseUrl}${path}`, {
        method,
        credentials: 'same-origin',
        headers:
          body === undefined
            ? { Accept: 'application/json' }
            : { Accept: 'application/json', 'Content-Type': 'application/json' },
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch {
      throw new ApiError(
        0,
        'NETWORK_UNAVAILABLE',
        'Forms AI could not be reached. Check your connection and try again.',
      );
    }
  }

  async #readJson(response) {
    try {
      return await response.json();
    } catch {
      return null;
    }
  }

  #failure(status, payload) {
    const body = payload?.error;
    const error = new ApiError(
      status,
      body?.code ?? 'INTERNAL_ERROR',
      body?.message ?? FALLBACK_MESSAGE,
      body?.details,
    );
    if (error.code === 'AUTHENTICATION_REQUIRED') {
      this.#sessionExpiredListeners.forEach((listener) => listener());
    }
    return error;
  }

  #queryString(query) {
    const parameters = new URLSearchParams();
    for (const [key, value] of Object.entries(query)) {
      if (value !== null && value !== undefined && value !== '') {
        parameters.set(key, String(value));
      }
    }
    const encoded = parameters.toString();
    return encoded ? `?${encoded}` : '';
  }
}
