import { useMemo } from 'react';
import { encode } from 'uqr';
import { ButtonLink } from '../ui/Button';
import { Icon } from '../ui/Icon';
import styles from './PublishedFormMessage.module.css';

const QUIET_ZONE_MODULES = 4;

function QrCode({ value, label, className }) {
  const { size, path } = useMemo(() => {
    const matrix = encode(value, { ecc: 'M', border: QUIET_ZONE_MODULES });
    const segments = [];
    matrix.data.forEach((row, y) => {
      row.forEach((dark, x) => {
        if (dark) {
          segments.push(`M${x} ${y}h1v1h-1z`);
        }
      });
    });
    return { size: matrix.size, path: segments.join('') };
  }, [value]);

  return (
    <svg
      className={className}
      viewBox={`0 0 ${size} ${size}`}
      role="img"
      aria-label={label}
      shapeRendering="crispEdges"
      xmlns="http://www.w3.org/2000/svg"
    >
      <rect width={size} height={size} fill="#ffffff" />
      <path d={path} fill="#000000" />
    </svg>
  );
}

export function PublishedFormMessage({ content, form }) {
  return (
    <section className={styles.card} aria-label="Google Form created">
      <p className={styles.headline}>
        <Icon name="check" size={18} />
        <span>{content}</span>
      </p>
      <p className={styles.details}>
        “{form.title}” · version {form.versionNumber}
      </p>
      <div className={styles.links}>
        <ButtonLink
          href={form.responderUrl}
          target="_blank"
          rel="noopener noreferrer"
          size="sm"
          icon={<Icon name="external" size={16} />}
        >
          Open form
        </ButtonLink>
        <ButtonLink
          href={form.editUrl}
          target="_blank"
          rel="noopener noreferrer"
          variant="secondary"
          size="sm"
          icon={<Icon name="external" size={16} />}
        >
          Open editor
        </ButtonLink>
      </div>
      <figure className={styles.qr}>
        <QrCode
          value={form.responderUrl}
          label={`QR code that opens the form “${form.title}”`}
          className={styles.qrImage}
        />
        <figcaption className={styles.caption}>Scan to open the form.</figcaption>
      </figure>
    </section>
  );
}
