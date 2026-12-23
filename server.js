require('dotenv').config();
const express = require('express');
const helmet = require('helmet');
const cors = require('cors');
const rateLimit = require('express-rate-limit');
const bcrypt = require('bcryptjs');
const jwt = require('jsonwebtoken');
const Database = require('better-sqlite3');
const path = require('path');
const fs = require('fs');

const app = express();
const port = Number(process.env.PORT || 3000);
const dataFile = path.resolve(process.env.DATABASE_FILE || './data/wisdom-tech.sqlite');
fs.mkdirSync(path.dirname(dataFile), { recursive: true });
const db = new Database(dataFile);
db.pragma('journal_mode = WAL');
db.pragma('foreign_keys = ON');

app.use(helmet({ contentSecurityPolicy: false }));
app.use(cors({ origin: process.env.CORS_ORIGIN || '*' }));
app.use(express.json({ limit: '200kb' }));
app.use(express.static(path.join(__dirname, 'public')));
app.use('/api/', rateLimit({ windowMs: 15 * 60 * 1000, limit: 180, standardHeaders: 'draft-7', legacyHeaders: false }));

db.exec(`
CREATE TABLE IF NOT EXISTS services (
  id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, description TEXT NOT NULL,
  active INTEGER NOT NULL DEFAULT 1, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS requests (
  id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, email TEXT NOT NULL,
  phone TEXT, service TEXT NOT NULL, details TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'New',
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS contacts (
  id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, email TEXT NOT NULL,
  phone TEXT, message TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'New',
  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS portfolio (
  id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, category TEXT NOT NULL,
  description TEXT NOT NULL, image_url TEXT, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE IF NOT EXISTS admins (
  id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT UNIQUE NOT NULL, password_hash TEXT NOT NULL
);
`);

const seedServices = [
['Website Design and Development','Professional, responsive websites for businesses, schools, organisations and personal brands.'],
['Android and iOS App Development','Mobile applications designed around your customers and business processes.'],
['Custom Software Development','Purpose-built systems for records, operations, reporting and workflows.'],
['E-commerce Website Development','Online stores with product catalogues, ordering and customer-friendly shopping.'],
['Graphics Design and Branding','Logos, brand identity, promotional materials and digital designs.'],
['UI/UX Design','Clear interfaces and user journeys designed around the people using them.'],
['Database Design and Management','Structured data solutions, database setup, maintenance and reporting.'],
['Domain Registration and Web Hosting','Help choosing domains, hosting, business email and website deployment.'],
['IT Consultancy and Technical Support','Technology advice, setup, troubleshooting and practical IT support.'],
['Website Maintenance and Security','Updates, backups, monitoring and routine website care.'],
['Computer Networking','Network planning, setup, connectivity and maintenance.']
];
if (db.prepare('SELECT COUNT(*) AS count FROM services').get().count === 0) {
  const insert = db.prepare('INSERT INTO services (name, description) VALUES (?, ?)');
  const seed = db.transaction(() => seedServices.forEach(s => insert.run(...s)));
  seed();
}

function adminAuth(req, res, next) {
  const token = (req.headers.authorization || '').replace(/^Bearer\s+/i, '');
  try {
    if (!token) throw new Error('missing');
    req.admin = jwt.verify(token, process.env.JWT_SECRET || 'development-secret-change-me');
    next();
  } catch {
    res.status(401).json({ error: 'Authentication required.' });
  }
}
function cleanString(value, max = 4000) {
  return typeof value === 'string' ? value.trim().slice(0, max) : '';
}

app.get('/api/health', (req, res) => res.json({ status: 'ok', app: 'Wisdom Tech Solutions API' }));
app.get('/api/services', (req, res) => {
  const services = db.prepare('SELECT id, name, description FROM services WHERE active = 1 ORDER BY id').all();
  res.json({ services });
});
app.get('/api/portfolio', (req, res) => {
  const projects = db.prepare('SELECT id, title, category, description, image_url FROM portfolio ORDER BY id DESC').all();
  res.json({ projects });
});
app.post('/api/requests', (req, res) => {
  const name = cleanString(req.body.name, 120);
  const email = cleanString(req.body.email, 190);
  const phone = cleanString(req.body.phone, 50);
  const service = cleanString(req.body.service, 160);
  const details = cleanString(req.body.details, 5000);
  if (!name || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || !service || !details) {
    return res.status(400).json({ error: 'Please provide your name, valid email, service and project details.' });
  }
  const result = db.prepare('INSERT INTO requests (name,email,phone,service,details) VALUES (?,?,?,?,?)')
    .run(name, email, phone, service, details);
  res.status(201).json({ message: 'Your service request has been submitted successfully.', requestId: result.lastInsertRowid });
});
app.post('/api/contact', (req, res) => {
  const name = cleanString(req.body.name, 120);
  const email = cleanString(req.body.email, 190);
  const phone = cleanString(req.body.phone, 50);
  const message = cleanString(req.body.message, 5000);
  if (!name || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || !message) {
    return res.status(400).json({ error: 'Please provide your name, valid email and message.' });
  }
  const result = db.prepare('INSERT INTO contacts (name,email,phone,message) VALUES (?,?,?,?)')
    .run(name, email, phone, message);
  res.status(201).json({ message: 'Your message has been received.', contactId: result.lastInsertRowid });
});
app.post('/api/admin/login', async (req, res) => {
  const email = cleanString(req.body.email, 190).toLowerCase();
  const password = cleanString(req.body.password, 200);
  const admin = db.prepare('SELECT * FROM admins WHERE email = ?').get(email);
  if (!admin || !(await bcrypt.compare(password, admin.password_hash))) {
    return res.status(401).json({ error: 'Email or password is incorrect.' });
  }
  const token = jwt.sign({ id: admin.id, email: admin.email }, process.env.JWT_SECRET || 'development-secret-change-me', { expiresIn: '8h' });
  res.json({ token, email: admin.email, expiresIn: '8h' });
});
app.get('/api/admin/summary', adminAuth, (req, res) => {
  res.json({
    requests: db.prepare('SELECT COUNT(*) AS count FROM requests').get().count,
    contacts: db.prepare('SELECT COUNT(*) AS count FROM contacts').get().count,
    services: db.prepare('SELECT COUNT(*) AS count FROM services').get().count,
    latestRequests: db.prepare('SELECT * FROM requests ORDER BY id DESC LIMIT 8').all()
  });
});
app.get('/api/admin/requests', adminAuth, (req, res) => res.json({ requests: db.prepare('SELECT * FROM requests ORDER BY id DESC').all() }));
app.patch('/api/admin/requests/:id', adminAuth, (req, res) => {
  const status = cleanString(req.body.status, 30);
  if (!['New','In Progress','Completed','Closed'].includes(status)) return res.status(400).json({ error: 'Invalid status.' });
  const result = db.prepare('UPDATE requests SET status = ? WHERE id = ?').run(status, Number(req.params.id));
  res.json({ updated: result.changes });
});
app.get('/api/admin/contacts', adminAuth, (req, res) => res.json({ contacts: db.prepare('SELECT * FROM contacts ORDER BY id DESC').all() }));
app.get('/api/admin/services', adminAuth, (req, res) => res.json({ services: db.prepare('SELECT * FROM services ORDER BY id').all() }));
app.post('/api/admin/services', adminAuth, (req, res) => {
  const name = cleanString(req.body.name, 160), description = cleanString(req.body.description, 1000);
  if (!name || !description) return res.status(400).json({ error: 'Name and description are required.' });
  const result = db.prepare('INSERT INTO services (name,description) VALUES (?,?)').run(name, description);
  res.status(201).json({ id: result.lastInsertRowid });
});
app.patch('/api/admin/services/:id', adminAuth, (req, res) => {
  const name = cleanString(req.body.name, 160), description = cleanString(req.body.description, 1000);
  if (!name || !description) return res.status(400).json({ error: 'Name and description are required.' });
  const result = db.prepare('UPDATE services SET name=?, description=? WHERE id=?').run(name, description, Number(req.params.id));
  res.json({ updated: result.changes });
});
app.delete('/api/admin/services/:id', adminAuth, (req, res) => {
  const result = db.prepare('DELETE FROM services WHERE id=?').run(Number(req.params.id));
  res.json({ deleted: result.changes });
});
app.post('/api/admin/portfolio', adminAuth, (req, res) => {
  const title = cleanString(req.body.title, 160), category = cleanString(req.body.category, 100);
  const description = cleanString(req.body.description, 2000), imageUrl = cleanString(req.body.image_url, 500);
  if (!title || !category || !description) return res.status(400).json({ error: 'Title, category and description are required.' });
  const result = db.prepare('INSERT INTO portfolio (title,category,description,image_url) VALUES (?,?,?,?)')
    .run(title, category, description, imageUrl || null);
  res.status(201).json({ id: result.lastInsertRowid });
});

app.get('/admin/setup', (req, res) => res.sendFile(path.join(__dirname, 'public', 'setup.html')));
app.get('/admin', (req, res) => res.sendFile(path.join(__dirname, 'public', 'admin.html')));

app.post('/api/setup/first-admin', async (req, res) => {
  if (process.env.NODE_ENV === 'production' && process.env.ALLOW_INITIAL_SETUP !== 'true') {
    return res.status(403).json({ error: 'Initial setup is disabled. Set ALLOW_INITIAL_SETUP=true temporarily for first setup.' });
  }
  if (db.prepare('SELECT COUNT(*) AS count FROM admins').get().count > 0) {
    return res.status(409).json({ error: 'An administrator already exists.' });
  }
  const email = cleanString(req.body.email, 190).toLowerCase();
  const password = cleanString(req.body.password, 200);
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || password.length < 12) {
    return res.status(400).json({ error: 'Enter a valid email and a password of at least 12 characters.' });
  }
  const hash = await bcrypt.hash(password, 12);
  db.prepare('INSERT INTO admins (email,password_hash) VALUES (?,?)').run(email, hash);
  res.status(201).json({ message: 'Administrator created. Disable initial setup now.' });
});

app.use((err, req, res, next) => {
  console.error(err);
  res.status(500).json({ error: 'Unexpected server error.' });
});
app.listen(port, () => console.log(`Wisdom Tech API listening on port ${port}`));
