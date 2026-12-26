import { useCallback, useState } from 'react';
import { useServices } from '../../context/ServicesContext';
import { useToast } from '../../context/ToastContext';
import { errorMessage } from '../../utils/messages';
import { Button } from '../ui/Button';
import { Icon } from '../ui/Icon';
import { Menu } from '../ui/Menu';

const SOURCE_LABELS = {
  AI: 'AI edit',
  MANUAL: 'Manual edit',
  IMPORT: 'Imported',
  REGENERATION: 'Regenerated',
  SUGGESTION_ACCEPTANCE: 'Suggestions added',
};

export function VersionPicker({ draftId, currentVersionId, currentVersionNumber, viewingVersionNumber, onSelect }) {
  const { drafts } = useServices();
  const { notify } = useToast();
  const [versions, setVersions] = useState([]);
  const [loadedFor, setLoadedFor] = useState(null);

  const load = useCallback(async () => {
    if (loadedFor === currentVersionId) {
      return;
    }
    setVersions([]);
    try {
      const page = await drafts.versions(draftId, null);
      setVersions(page.items);
      setLoadedFor(currentVersionId);
    } catch (error) {
      notify(errorMessage(error));
    }
  }, [currentVersionId, draftId, drafts, loadedFor, notify]);

  const items = versions.map((version) => ({
    key: version.id,
    label: `Version ${version.versionNumber}${version.id === currentVersionId ? ' (latest)' : ''}`,
    description: `${SOURCE_LABELS[version.source]} · ${new Date(version.createdAt).toLocaleString(undefined, {
      month: 'short',
      day: 'numeric',
      hour: 'numeric',
      minute: '2-digit',
    })}`,
    onSelect: () => onSelect(version),
  }));

  return (
    <Menu
      label="Version history"
      items={
        items.length > 0
          ? items
          : [{ key: 'loading', label: 'Loading versions…', disabled: true, onSelect: () => undefined }]
      }
      renderTrigger={({ open, toggle, id, menuId }) => (
        <Button
          id={id}
          variant="secondary"
          size="sm"
          icon={<Icon name="history" size={16} />}
          aria-haspopup="menu"
          aria-expanded={open}
          aria-controls={open ? menuId : undefined}
          aria-label={`Version ${viewingVersionNumber} of ${currentVersionNumber}. Open version history`}
          onClick={() => {
            void load();
            toggle();
          }}
        >
          v{viewingVersionNumber}
        </Button>
      )}
    />
  );
}
