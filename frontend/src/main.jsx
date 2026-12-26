import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { createServices } from './api/services';
import { App } from './App';
import './styles/tokens.css';
import './styles/base.css';
import './styles/motion.css';

const container = document.getElementById('root');

if (container) {
  createRoot(container).render(
    <StrictMode>
      <App services={createServices()} />
    </StrictMode>,
  );
}
