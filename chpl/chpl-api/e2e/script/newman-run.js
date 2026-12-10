const async = require('async');
const newman = require('newman');
const path = require('path');

const collection_path = path.resolve('chpl/chpl-api/e2e/collections');
const reports_path = path.resolve('newman');
const data_path = path.resolve('chpl/chpl-api/e2e/data');

const commonOptions = {
  reporters: ['junit','cli'],
  insecure: true,
  environment: 'chpl/chpl-api/e2e/env/' + process.argv[2] + '.postman_environment.json',
};

const acbControllerTests = {
  ...commonOptions,
  collection: collection_path + '/acb-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/acb-controller-tests.xml',
    },
  },
};

const certifiedProductControllerDataTests = {
  ...commonOptions,
  collection: collection_path + '/certified-product-controller.postman_collection.json',
  folder: 'GET : certified_product: data driven tests',
  iterationData: data_path + '/chplproductnumbers-test-data.json',
  reporter: {
    junit: {
      export: reports_path + '/certified-product-controller-data-tests.xml',
    },
  },
};

const certifiedProductControllerNoDataTests = {
  ...commonOptions,
  collection: collection_path + '/certified-product-controller.postman_collection.json',
  folder: 'GET : certified_products: non-data driven tests',
  reporter: {
    junit: {
      export: reports_path + '/certified-product-controller-nodata-tests.xml',
    },
  },
};

const complaintControllerTests = {
  ...commonOptions,
  collection: collection_path + '/complaint-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/complaint-controller-tests.xml',
    },
  },
};

const developerControllerDataTests = {
  ...commonOptions,
  collection: collection_path + '/developer-controller.postman_collection.json',
  folder: 'GET : Developers: data driven tests',
  iterationData: data_path + '/developerIds-test-data.json',
  reporter: {
    junit: {
      export: reports_path + '/developer-controller-data-tests.xml',
    },
  },
};

const developerControllerNoDataTests = {
  ...commonOptions,
  collection: collection_path + '/developer-controller.postman_collection.json',
  folder: 'GET : Developers: non-data driven tests',
  reporter: {
    junit: {
      export: reports_path + '/developer-controller-nodata-tests.xml',
    },
  },
};

const productsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/products-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/products-controller-tests.xml',
    },
  },
};

const productVersionControllerTests = {
  ...commonOptions,
  collection: collection_path + '/product-version-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/product-version-controller-tests.xml',
    },
  },
};

const schedulesControllerTests = {
  ...commonOptions,
  collection: collection_path + '/schedules-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/schedules-controller-tests.xml',
    },
  },
};

const statusControllerTests = {
  ...commonOptions,
  collection: collection_path + '/status-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/status-controller-tests.xml',
    },
  },
};

const testinglabControllerTests = {
  ...commonOptions,
  collection: collection_path + '/testing-lab-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/testing-lab-controller-tests.xml',
    },
  },
};

const surveillanceReportControllerTests = {
  ...commonOptions,
  collection: collection_path + '/surveillance-report-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/surveillance-report-controller-tests.xml',
    },
  },
};

const searchControllerTests = {
  ...commonOptions,
  collection: collection_path + '/search-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/search-controller-tests.xml',
    },
  },
};

const searchActivityControllerTests = {
  ...commonOptions,
  collection: collection_path + '/search-activity-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/search-activity-controller-tests.xml',
    },
  },
};

const searchDevelopersControllerTests = {
  ...commonOptions,
  collection: collection_path + '/search-developers.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/search-developers-controller-tests.xml',
    },
  },
};

const promotinginteroperabilityControllerTests = {
  ...commonOptions,
  collection: collection_path + '/promoting-interoperability-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/promoting-interoperability-controller-tests.xml',
    },
  },
};

const certificationidControllerTests = {
  ...commonOptions,
  collection: collection_path + '/certification-id-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/certification-id-controller-tests.xml',
    },
  },
};

const activityControllerTests = {
  ...commonOptions,
  collection: collection_path + '/activity-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/activity-controller-tests.xml',
    },
  },
};

const changerequestsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/change-requests-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/change-requests-controller-tests.xml',
    },
  },
};

const ucdProcessesControllerTests = {
  ...commonOptions,
  collection: collection_path + '/ucd-processes-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/ucd-processes-controller-tests.xml',
    },
  },
};

const qmsStandardsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/qms-standards-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/qms-standards-controller-tests.xml',
    },
  },
};

const accessibilityStandardsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/accessibility-standards-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/accessibility-standards-controller-tests.xml',
    },
  },
};

const functionalityTestedControllerTests = {
  ...commonOptions,
  collection: collection_path + '/functionality-tested-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/functionality-tested-controller-tests.xml',
    },
  },
};

const searchComplaintsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/search-complaints-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/search-complaints-controller-tests.xml',
    },
  },
};

const testToolsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/test-tools-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/test-tools-controller-tests.xml',
    },
  },
};

const rulesControllerTests = {
  ...commonOptions,
  collection: collection_path + '/rules-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/rules-controller-tests.xml',
    },
  },
};

const reportDataControllerTests = {
  ...commonOptions,
  collection: collection_path + '/report-data.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/report-data-controller-tests.xml',
    },
  },
};

const reportDataCriteriaAttributesControllerTests = {
  ...commonOptions,
  collection: collection_path + '/report-data-criteria-attributes.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/report-data-criteria-attributes-controller-tests.xml',
    },
  },
};

const reportDataListingAttributesControllerTests = {
  ...commonOptions,
  collection: collection_path + '/report-data-listing-attributes.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/report-data-listing-attributes-controller-tests.xml',
    },
  },
};

const reportDataSvapControllerTests = {
  ...commonOptions,
  collection: collection_path + '/report-data-svaps.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/report-data-svaps-controller-tests.xml',
    },
  },
};

const reportDataNonConformitiesControllerTests = {
  ...commonOptions,
  collection: collection_path + '/report-data-non-conformities.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/report-data-non-conformities-controller-tests.xml',
    },
  },
};

const subscriptionsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/search-subscriptions-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/search-subscriptions-controller-tests.xml',
    },
  },
};

const targetedUsersControllerTests = {
  ...commonOptions,
  collection: collection_path + '/targeted-users-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/targeted-users-controller-tests.xml',
    },
  },
};

const surveillanceControllerTests = {
  ...commonOptions,
  collection: collection_path + '/surveillance-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/surveillance-controller-tests.xml',
    },
  },
};

const conformanceMethodsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/conformance-methods-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/conformance-methods-controller-tests.xml',
    },
  },
};     
      
const searchQuestionableActivityControllerTests = {
  ...commonOptions,
  collection: collection_path + '/search-questionable-activity-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/search-questionable-activity-controller-tests.xml',
    },
  },
};

const announcementsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/announcements-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/announcements-controller-tests.xml',
    },
  },
};

const questionableUrlsControllerTests = {
  ...commonOptions,
  collection: collection_path + '/report-data-questionable-urls-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/report-data-questionable-urls-controller-tests.xml',
    },
  },
};      
      
const reportDataCriteriaUpToDateControllerTests = {
  ...commonOptions,
  collection: collection_path + '/report-data-criteria-up-to-date.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/report-data-criteria-up-to-date-controller-tests.xml',
    },
  },
};

const reportDataQuestionableActivityControllerTests = {
  ...commonOptions,
  collection: collection_path + '/report-data-questionable-activity.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/report-data-questionable-activity-controller-tests.xml',
    },
  },
};

const listingPerformanceBaselinesDataTests = {
  ...commonOptions,
  collection: collection_path + '/listing-performance-baselines.postman_collection.json',
  folder: 'Listing performance tests - GET iterates Certified Product IDs',
  iterationData: data_path + '/certifiedproductids-test-data.json',
  reporter: {
    junit: {
      export: reports_path + '/listing-performance-baselines-tests.xml',
    },
  },
};

const listingPerformancePutFirstListingTests = {
  ...commonOptions,
  collection: collection_path + '/listing-performance-baselines.postman_collection.json',
  folder: 'Listing performance tests - PUT Certified Product ID 10727',
  reporter: {
    junit: {
      export: reports_path + '/listing-performance-baselines-put-10727-tests.xml',
    },
  },
};

const listingPerformancePutSecondListingTests = {
  ...commonOptions,
  collection: collection_path + '/listing-performance-baselines.postman_collection.json',
  folder: 'Listing performance tests - PUT Certified Product ID 11708',
  reporter: {
    junit: {
      export: reports_path + '/listing-performance-baselines-put-11708-tests.xml',
    },
  },
};

const searchTargetedUsersControllerTests = {
  ...commonOptions,
  collection: collection_path + '/search-targeted-users-controller.postman_collection.json',
  reporter: {
    junit: {
      export: reports_path + '/search-targeted-users-controller-tests.xml',
    },
  },
};

const jobs = [
  cb => newman.run(acbControllerTests,cb),
  cb => newman.run(accessibilityStandardsControllerTests,cb),
  cb => newman.run(promotinginteroperabilityControllerTests,cb),
  cb => newman.run(certifiedProductControllerDataTests,cb),
  cb => newman.run(certifiedProductControllerNoDataTests,cb),
  cb => newman.run(complaintControllerTests,cb),
  cb => newman.run(developerControllerDataTests,cb),
  cb => newman.run(developerControllerNoDataTests,cb),
  cb => newman.run(functionalityTestedControllerTests,cb),
  cb => newman.run(productsControllerTests,cb),
  cb => newman.run(productVersionControllerTests,cb),
  cb => newman.run(statusControllerTests,cb),
  cb => newman.run(testinglabControllerTests,cb),
  cb => newman.run(schedulesControllerTests,cb),
  cb => newman.run(surveillanceReportControllerTests,cb),
  cb => newman.run(searchControllerTests,cb),
  cb => newman.run(searchActivityControllerTests,cb),
  cb => newman.run(searchDevelopersControllerTests,cb),
  cb => newman.run(certificationidControllerTests,cb),
  cb => newman.run(activityControllerTests,cb),
  cb => newman.run(changerequestsControllerTests,cb),
  cb => newman.run(qmsStandardsControllerTests,cb),
  cb => newman.run(ucdProcessesControllerTests,cb),
  cb => newman.run(reportDataControllerTests,cb),
  cb => newman.run(reportDataCriteriaAttributesControllerTests,cb),
  cb => newman.run(reportDataListingAttributesControllerTests,cb),
  cb => newman.run(reportDataSvapControllerTests,cb),
  cb => newman.run(rulesControllerTests,cb),
  cb => newman.run(searchComplaintsControllerTests,cb),
  cb => newman.run(testToolsControllerTests,cb),
  cb => newman.run(subscriptionsControllerTests,cb),
  cb => newman.run(targetedUsersControllerTests,cb),
  cb => newman.run(surveillanceControllerTests,cb),
  cb => newman.run(conformanceMethodsControllerTests,cb),
  cb => newman.run(searchQuestionableActivityControllerTests,cb),
  cb => newman.run(announcementsControllerTests,cb),
  cb => newman.run(questionableUrlsControllerTests,cb),
  cb => newman.run(reportDataCriteriaUpToDateControllerTests,cb),
  cb => newman.run(reportDataNonConformitiesControllerTests,cb),
  cb => newman.run(reportDataQuestionableActivityControllerTests,cb),
  cb => newman.run(listingPerformanceBaselinesDataTests,cb),
  cb => newman.run(listingPerformancePutFirstListingTests,cb),
  cb => newman.run(searchTargetedUsersControllerTests,cb),
  cb => newman.run(listingPerformancePutSecondListingTests,cb),
  ];

const responseCallback = (err) => {
  err && console.error(err);
};

async.series(jobs, responseCallback);
