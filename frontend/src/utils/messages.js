import { ApiError } from '../api/apiClient';

export function errorMessage(error) {
  return error instanceof ApiError ? error.message : 'Something went wrong. Please try again.';
}

export function errorField(error) {
  if (!(error instanceof ApiError)) {
    return null;
  }
  if (error.code === 'EMAIL_ALREADY_REGISTERED') {
    return 'email';
  }
  const field = error.details?.field;
  return typeof field === 'string' ? field : null;
}

const GOOGLE_RETURN_MESSAGES = {
  connected: 'Google connected. You can now create Google Forms and Google Sheets from Forms AI.',
  denied: 'Google access was not granted.',
  error: 'Google could not be connected. Please try again.',
};

export function googleReturnMessage(status) {
  return GOOGLE_RETURN_MESSAGES[status] ?? 'Google could not be connected. Please try again.';
}
