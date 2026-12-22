import './styles.css';
import { mountCalculator } from './ui/app';
import { enableOffline } from './ui/offline';

const root = document.querySelector<HTMLElement>('[data-calculator]');
if (!root) throw new Error('Calculator root element is missing');
mountCalculator(root);

// Only the built app has a sw.js; the dev server must always serve fresh files.
if (import.meta.env.PROD) enableOffline();
