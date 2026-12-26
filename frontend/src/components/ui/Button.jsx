import { forwardRef } from 'react';
import { Icon } from './Icon';
import { Spinner } from './Spinner';
import styles from './Button.module.css';

export function buttonClassName({ variant = 'primary', size = 'md', block = false }, extra) {
  return [styles.button, styles[variant], styles[size], block ? styles.block : '', extra ?? '']
    .filter(Boolean)
    .join(' ');
}

export function Button({
  variant,
  size,
  block,
  loading = false,
  icon,
  children,
  className,
  disabled,
  type = 'button',
  ...rest
}) {
  return (
    <button
      {...rest}
      type={type}
      className={buttonClassName({ variant, size, block }, className)}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
    >
      {loading ? <Spinner size={16} /> : icon}
      <span>{children}</span>
    </button>
  );
}

export function ButtonLink({ variant, size, block, icon, children, className, ...rest }) {
  return (
    <a {...rest} className={buttonClassName({ variant, size, block }, className)}>
      {icon}
      <span>{children}</span>
    </a>
  );
}

export const IconButton = forwardRef(function IconButton(
  { icon, label, variant = 'plain', tooltip = true, iconSize = 20, className, type = 'button', ...rest },
  ref,
) {
  return (
    <span className={styles.wrapper}>
      <button
        {...rest}
        ref={ref}
        type={type}
        aria-label={label}
        className={[styles.iconButton, styles[variant], className ?? ''].filter(Boolean).join(' ')}
      >
        <Icon name={icon} size={iconSize} />
      </button>
      {tooltip ? (
        <span className={styles.tooltip} role="presentation" aria-hidden="true">
          {label}
        </span>
      ) : null}
    </span>
  );
});
