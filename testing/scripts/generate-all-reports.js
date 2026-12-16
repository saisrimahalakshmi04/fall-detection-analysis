const { generateExcelReport } = require('./generate-excel-report');
const { generateHtmlAndMasterReports } = require('./generate-html-report');

async function generateAllReports() {
  const htmlInfo = await generateHtmlAndMasterReports();
  const excelPath = await generateExcelReport();
  return { ...htmlInfo, excelPath };
}

if (require.main === module) {
  generateAllReports().catch((err) => {
    console.error('[report] Failed:', err);
    process.exit(1);
  });
}

module.exports = { generateAllReports };
