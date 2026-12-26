import styles from './Logo.module.css';

export function Logo({ size = 32, withWordmark = false, decorative = false }) {
  const source = size > 64 ? '/brand/forms-ai-logo-512.png' : '/brand/forms-ai-logo-192.png';
  return (
    <span className={styles.logo}>
      <img
        className={styles.mark}
        src={source}
        width={size}
        height={size}
        alt={decorative || withWordmark ? '' : 'Forms AI'}
        draggable={false}
      />
      {withWordmark ? <span className={styles.wordmark}>Forms AI</span> : null}
    </span>
  );
}
