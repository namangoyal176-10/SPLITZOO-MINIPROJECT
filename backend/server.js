const express = require('express');
const sqlite3 = require('sqlite3').verbose();
const cors = require('cors');
const bodyParser = require('body-parser');

const app = express();
app.use(cors());
app.use(bodyParser.json({ limit: '10mb' }));

const db = new sqlite3.Database('./splitzoo.db');

// Create table for storing our JSON arrays (easy cloud save approach)
db.serialize(() => {
    db.run(`CREATE TABLE IF NOT EXISTS store (
        key TEXT PRIMARY KEY,
        value TEXT
    )`);
});

// Endpoint to push local app data to backend
app.post('/api/sync', (req, res) => {
    const expensesJson = JSON.stringify(req.body.expenses || []);
    const membersJson = JSON.stringify(req.body.members || []);
    
    db.serialize(() => {
        const stmt = db.prepare("INSERT OR REPLACE INTO store (key, value) VALUES (?, ?)");
        stmt.run('expenses', expensesJson);
        stmt.run('members', membersJson);
        stmt.finalize();
    });
    
    res.json({ success: true, message: "Successfully synced to cloud!" });
});

// Endpoint to pull cloud data down to local app
app.get('/api/sync', (req, res) => {
    db.get("SELECT value FROM store WHERE key = 'expenses'", (err, rowExp) => {
        db.get("SELECT value FROM store WHERE key = 'members'", (err, rowMem) => {
            res.json({
                success: true,
                expenses: rowExp ? JSON.parse(rowExp.value) : [],
                members: rowMem ? JSON.parse(rowMem.value) : []
            });
        });
    });
});

const PORT = 3000;
app.listen(PORT, () => {
    console.log("=========================================");
    console.log(`🚀 SplitZoo Backend running on port ${PORT}`);
    console.log("=========================================");
    console.log("To connect your Android Emulator to this backend:");
    console.log("The app is already configured to use http://10.0.2.2:3000");
});
