const fs = require('fs');
const path = require('path');
const { Client } = require('pg');
require('dotenv').config({ path: path.join(__dirname, '../.env') });

async function compareDefinitions() {
  const dbUrl = process.env.DIRECT_URL || process.env.DATABASE_URL;
  if (!dbUrl) {
    console.error('DIRECT_URL or DATABASE_URL is missing.');
    process.exit(1);
  }

  const parsedUrl = new URL(dbUrl);
  parsedUrl.searchParams.delete('sslmode');

  const client = new Client({
    connectionString: parsedUrl.toString(),
    ssl: { rejectUnauthorized: false },
  });

  await client.connect();

  try {
    console.log('--- FETCHING LIVE DATABASE CATALOG ---');

    // 1. Enums
    const liveEnumsRes = await client.query(`
      SELECT t.typname as enum_name, array_agg(e.enumlabel ORDER BY e.enumsortorder) as values
      FROM pg_type t
      JOIN pg_enum e ON t.oid = e.enumtypid
      JOIN pg_namespace n ON n.oid = t.typnamespace
      WHERE n.nspname = 'public'
      GROUP BY t.typname
      ORDER BY t.typname;
    `);

    // 2. Tables & Columns
    const liveColsRes = await client.query(`
      SELECT 
        table_name, 
        column_name, 
        data_type, 
        udt_name, 
        is_nullable, 
        column_default,
        is_identity,
        identity_generation
      FROM information_schema.columns
      WHERE table_schema = 'public'
      ORDER BY table_name, ordinal_position;
    `);

    // 3. Primary Keys
    const livePkRes = await client.query(`
      SELECT tc.table_name, ccu.column_name, tc.constraint_name
      FROM information_schema.table_constraints tc
      JOIN information_schema.constraint_column_usage ccu
        ON tc.constraint_name = ccu.constraint_name AND tc.table_schema = ccu.table_schema
      WHERE tc.constraint_type = 'PRIMARY KEY' AND tc.table_schema = 'public'
      ORDER BY tc.table_name, ccu.column_name;
    `);

    // 4. Unique Constraints
    const liveUqRes = await client.query(`
      SELECT tc.table_name, kcu.column_name, tc.constraint_name
      FROM information_schema.table_constraints tc
      JOIN information_schema.key_column_usage kcu
        ON tc.constraint_name = kcu.constraint_name AND tc.table_schema = kcu.table_schema
      WHERE tc.constraint_type = 'UNIQUE' AND tc.table_schema = 'public'
      ORDER BY tc.table_name, kcu.column_name;
    `);

    // 5. Check Constraints
    const liveCheckRes = await client.query(`
      SELECT tc.table_name, tc.constraint_name, cc.check_clause
      FROM information_schema.table_constraints tc
      JOIN information_schema.check_constraints cc
        ON tc.constraint_name = cc.constraint_name AND tc.table_schema = cc.constraint_schema
      WHERE tc.constraint_type = 'CHECK' AND tc.table_schema = 'public'
      ORDER BY tc.table_name, tc.constraint_name;
    `);

    // 6. Foreign Keys
    const liveFkRes = await client.query(`
      SELECT
        tc.table_name,
        kcu.column_name,
        ccu.table_name AS foreign_table_name,
        ccu.column_name AS foreign_column_name,
        rc.update_rule,
        rc.delete_rule,
        tc.constraint_name
      FROM information_schema.table_constraints tc
      JOIN information_schema.key_column_usage kcu
        ON tc.constraint_name = kcu.constraint_name AND tc.table_schema = kcu.table_schema
      JOIN information_schema.referential_constraints rc
        ON tc.constraint_name = rc.constraint_name AND tc.table_schema = rc.constraint_schema
      JOIN information_schema.constraint_column_usage ccu
        ON ccu.constraint_name = tc.constraint_name AND ccu.table_schema = tc.table_schema
      WHERE tc.constraint_type = 'FOREIGN KEY' AND tc.table_schema = 'public'
      ORDER BY tc.table_name, kcu.column_name;
    `);

    // 7. Indexes
    const liveIdxRes = await client.query(`
      SELECT tablename, indexname, indexdef
      FROM pg_indexes
      WHERE schemaname = 'public'
      ORDER BY tablename, indexname;
    `);

    // 8. Sequences
    const liveSeqRes = await client.query(`
      SELECT sequence_name, data_type, start_value, minimum_value, maximum_value, increment
      FROM information_schema.sequences
      WHERE sequence_schema = 'public';
    `);

    // 9. Extensions
    const liveExtRes = await client.query(`
      SELECT extname, extversion FROM pg_extension;
    `);

    // Parse baseline migration.sql
    console.log('--- PARSING BASELINE MIGRATION.SQL ---');
    const migrationSqlPath = path.join(__dirname, '../prisma/migrations/0_init/migration.sql');
    const sqlText = fs.readFileSync(migrationSqlPath, 'utf8');

    // Parse enums from SQL
    const sqlEnums = {};
    const enumRegex = /CREATE TYPE "([^"]+)" AS ENUM \(([^)]+)\);/g;
    let match;
    while ((match = enumRegex.exec(sqlText)) !== null) {
      const eName = match[1];
      const vals = match[2].split(',').map(s => s.trim().replace(/^'|'$/g, ''));
      sqlEnums[eName] = vals;
    }

    // Parse CREATE TABLE statements
    const sqlTables = {};
    const tableRegex = /CREATE TABLE "([^"]+)" \(([\s\S]*?)\n\);/g;
    while ((match = tableRegex.exec(sqlText)) !== null) {
      const tName = match[1];
      const body = match[2];
      const lines = body.split('\n').map(l => l.trim()).filter(l => l && !l.startsWith('--'));
      
      const cols = {};
      let pk = null;
      for (const line of lines) {
        if (line.startsWith('CONSTRAINT') && line.includes('PRIMARY KEY')) {
          const pkMatch = line.match(/PRIMARY KEY \("([^"]+)"\)/);
          if (pkMatch) pk = pkMatch[1];
          continue;
        }
        const colMatch = line.match(/^"([^"]+)"\s+([A-Z0-9_()"]+)(.*)$/);
        if (colMatch) {
          const colName = colMatch[1];
          const colType = colMatch[2];
          const rest = colMatch[3];
          const isNullable = !rest.includes('NOT NULL');
          let defVal = null;
          const defMatch = rest.match(/DEFAULT\s+([^,]+)/);
          if (defMatch) {
            defVal = defMatch[1].trim();
          }
          cols[colName] = { type: colType, isNullable, default: defVal };
        }
      }
      sqlTables[tName] = { cols, pk };
    }

    // Parse FKs from SQL
    const sqlFks = [];
    const fkRegex = /ALTER TABLE "([^"]+)" ADD CONSTRAINT "([^"]+)" FOREIGN KEY \("([^"]+)"\) REFERENCES "([^"]+)"\("([^"]+)"\) ON DELETE ([A-Z ]+) ON UPDATE ([A-Z ]+);/g;
    while ((match = fkRegex.exec(sqlText)) !== null) {
      sqlFks.push({
        table: match[1],
        constraint: match[2],
        column: match[3],
        foreignTable: match[4],
        foreignColumn: match[5],
        onDelete: match[6].trim(),
        onUpdate: match[7].trim(),
      });
    }

    // Parse Indexes from SQL
    const sqlIndexes = [];
    const idxRegex = /CREATE (UNIQUE )?INDEX "([^"]+)" ON "([^"]+)"\(([^)]+)\);/g;
    while ((match = idxRegex.exec(sqlText)) !== null) {
      sqlIndexes.push({
        isUnique: !!match[1],
        indexName: match[2],
        table: match[3],
        columns: match[4].split(',').map(s => s.trim().replace(/"/g, '')),
      });
    }

    // COMPARE ENUMS
    const enumDiffs = [];
    const liveEnumNames = liveEnumsRes.rows.map(r => r.enum_name);
    const sqlEnumNames = Object.keys(sqlEnums);
    for (const le of liveEnumsRes.rows) {
      const liveVals = Array.isArray(le.values)
        ? le.values
        : le.values.replace(/^{|}$/g, '').split(',');
      if (!sqlEnums[le.enum_name]) {
        enumDiffs.push({ enum: le.enum_name, diff: 'Missing in migration.sql' });
      } else {
        const sqlVals = sqlEnums[le.enum_name];
        const vDiff = liveVals
          .filter(v => !sqlVals.includes(v))
          .concat(sqlVals.filter(v => !liveVals.includes(v)));
        if (vDiff.length > 0) {
          enumDiffs.push({ enum: le.enum_name, liveValues: liveVals, sqlValues: sqlVals });
        }
      }
    }

    // COMPARE TABLES & COLUMNS
    const tableDiffs = [];
    const liveTables = [...new Set(liveColsRes.rows.map(r => r.table_name))];
    for (const lt of liveTables) {
      if (!sqlTables[lt]) {
        tableDiffs.push({ table: lt, diff: 'Table missing in migration.sql' });
        continue;
      }
      const liveTCols = liveColsRes.rows.filter(r => r.table_name === lt);
      const sqlTCols = sqlTables[lt].cols;
      for (const lc of liveTCols) {
        if (!sqlTCols[lc.column_name]) {
          tableDiffs.push({ table: lt, column: lc.column_name, diff: 'Column missing in migration.sql' });
        } else {
          const sc = sqlTCols[lc.column_name];
          const liveNull = lc.is_nullable === 'YES';
          if (liveNull !== sc.isNullable) {
            tableDiffs.push({
              table: lt,
              column: lc.column_name,
              diff: `Nullability mismatch: live=${lc.is_nullable}, sql=${sc.isNullable ? 'NULL' : 'NOT NULL'}`,
            });
          }
        }
      }
    }

    // COMPARE FOREIGN KEYS
    const fkDiffs = [];
    for (const lfk of liveFkRes.rows) {
      const matchFk = sqlFks.find(
        sfk =>
          sfk.table === lfk.table_name &&
          sfk.column === lfk.column_name &&
          sfk.foreignTable === lfk.foreign_table_name &&
          sfk.foreignColumn === lfk.foreign_column_name
      );
      if (!matchFk) {
        fkDiffs.push({ fk: lfk.constraint_name, diff: 'Missing or mismatched in migration.sql' });
      } else {
        if (matchFk.onDelete !== lfk.delete_rule || matchFk.onUpdate !== lfk.update_rule) {
          fkDiffs.push({
            fk: lfk.constraint_name,
            diff: `Action mismatch: live(del=${lfk.delete_rule},upd=${lfk.update_rule}) vs sql(del=${matchFk.onDelete},upd=${matchFk.onUpdate})`,
          });
        }
      }
    }

    // COMPARE INDEXES
    const pkIndexes = liveIdxRes.rows.filter(r => r.indexname.endsWith('_pkey'));
    const explicitLiveIndexes = liveIdxRes.rows.filter(r => !r.indexname.endsWith('_pkey'));
    const indexDiffs = [];
    for (const lidx of explicitLiveIndexes) {
      const matchIdx = sqlIndexes.find(sidx => sidx.indexName === lidx.indexname);
      if (!matchIdx) {
        indexDiffs.push({ index: lidx.indexname, table: lidx.tablename, diff: 'Missing in migration.sql' });
      }
    }

    const report = {
      timestamp: new Date().toISOString(),
      liveCatalog: {
        enumsCount: liveEnumsRes.rows.length,
        tablesCount: liveTables.length,
        columnsCount: liveColsRes.rows.length,
        primaryKeysCount: livePkRes.rows.length,
        uniqueConstraintsCount: liveUqRes.rows.length,
        checkConstraintsCount: liveCheckRes.rows.length,
        foreignKeysCount: liveFkRes.rows.length,
        indexesCount: liveIdxRes.rows.length,
        pkIndexesCount: pkIndexes.length,
        explicitIndexesCount: explicitLiveIndexes.length,
        sequencesCount: liveSeqRes.rows.length,
        extensions: liveExtRes.rows.map(r => `${r.extname} (${r.extversion})`),
      },
      baselineSql: {
        enumsCount: sqlEnumNames.length,
        tablesCount: Object.keys(sqlTables).length,
        foreignKeysCount: sqlFks.length,
        indexesCount: sqlIndexes.length,
      },
      discrepancies: {
        enumDiffs,
        tableDiffs,
        fkDiffs,
        indexDiffs,
      },
      parityResult: {
        enumsIdentical: enumDiffs.length === 0,
        tablesIdentical: tableDiffs.length === 0,
        foreignKeysIdentical: fkDiffs.length === 0,
        indexesIdentical: indexDiffs.length === 0,
      },
    };

    fs.writeFileSync(
      path.join(__dirname, 'baseline_equivalence_report.json'),
      JSON.stringify(report, null, 2),
      'utf8'
    );

    console.log('\n=== BASELINE EQUIVALENCE SUMMARY ===');
    console.log('Live Enums:        ', report.liveCatalog.enumsCount, ' | Baseline SQL: ', report.baselineSql.enumsCount, ' | Diff:', enumDiffs.length);
    console.log('Live Tables:       ', report.liveCatalog.tablesCount, ' | Baseline SQL: ', report.baselineSql.tablesCount, ' | Diff:', tableDiffs.length);
    console.log('Live Columns:      ', report.liveCatalog.columnsCount);
    console.log('Live Foreign Keys: ', report.liveCatalog.foreignKeysCount, ' | Baseline SQL: ', report.baselineSql.foreignKeysCount, ' | Diff:', fkDiffs.length);
    console.log('Live Indexes:      ', report.liveCatalog.indexesCount, ' | Baseline SQL: ', report.baselineSql.indexesCount);
    console.log('Live Extensions:   ', report.liveCatalog.extensions.join(', '));
    console.log('Full comparison saved to: baseline_equivalence_report.json');
  } finally {
    await client.end();
  }
}

compareDefinitions().catch(err => {
  console.error('Comparison error:', err);
  process.exit(1);
});
