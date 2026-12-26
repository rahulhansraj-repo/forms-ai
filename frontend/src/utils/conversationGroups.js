const GROUP_ORDER = ['Today', 'Yesterday', 'Previous 7 Days', 'Older'];
const DAY_MS = 24 * 60 * 60 * 1000;

function startOfDay(moment) {
  return new Date(moment.getFullYear(), moment.getMonth(), moment.getDate()).getTime();
}

function groupLabelFor(updatedAt, now) {
  const today = startOfDay(now);
  const day = startOfDay(updatedAt);
  if (day >= today) {
    return 'Today';
  }
  if (day >= today - DAY_MS) {
    return 'Yesterday';
  }
  if (day >= today - 7 * DAY_MS) {
    return 'Previous 7 Days';
  }
  return 'Older';
}

export function groupConversations(conversations, now) {
  const buckets = new Map();
  for (const conversation of conversations) {
    const label = groupLabelFor(new Date(conversation.updatedAt), now);
    buckets.set(label, [...(buckets.get(label) ?? []), conversation]);
  }
  return GROUP_ORDER.filter((label) => buckets.has(label)).map((label) => ({
    label,
    conversations: buckets.get(label) ?? [],
  }));
}

export function formatConversationTime(updatedAt, now) {
  const moment = new Date(updatedAt);
  const label = groupLabelFor(moment, now);
  if (label === 'Today' || label === 'Yesterday') {
    return moment.toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' });
  }
  return moment.toLocaleDateString(undefined, {
    month: 'short',
    day: 'numeric',
    ...(moment.getFullYear() === now.getFullYear() ? {} : { year: 'numeric' }),
  });
}
