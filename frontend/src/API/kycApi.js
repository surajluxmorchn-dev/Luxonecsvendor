import axiosClient from "./axiosClient";

export const kycClient = axiosClient;

export const getKycErrorMessage = (error, fallback = "Operation failed. Please try again.") => {
  if (error.response?.data) {
    const data = error.response.data;
    if (typeof data === "string") return data;
    if (data.error) return data.error;
    if (data.message) return data.message;
    if (Array.isArray(data.errors) && data.errors.length > 0) {
      return data.errors.map((e) => e.defaultMessage || e.message).join(", ");
    }
    if (typeof data === "object") {
      const messages = Object.values(data).filter(
        (v) => typeof v === "string" && v.length > 0,
      );
      if (messages.length > 0) return messages.join(". ");
    }
  }
  if (error.message) return error.message;
  return fallback;
};


export const formatDobForBackend = (dateString) => {
  if (!dateString) return "";
  const trimmed = String(dateString).trim();
  if (/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) {
    const [year, month, day] = trimmed.split("-");
    return `${day}-${month}-${year}`;
  }
  return trimmed;
};


export async function submitVendorKyc({
  aadhaarNumber,
  aadhaarName,
  dateOfBirth,
  panNumber,
  panName,
  aadhaarFrontFile,
  aadhaarBackFile,
  panFile,
}) {
  const formData = new FormData();
  formData.append("aadhaarNumber", (aadhaarNumber || "").toString().replace(/\s+/g, "").trim());
  formData.append("aadhaarName", (aadhaarName || "").trim());
  formData.append("dateOfBirth", formatDobForBackend(dateOfBirth));
  formData.append("panNumber", (panNumber || "").trim().toUpperCase());
  formData.append("panName", (panName || "").trim());

  if (aadhaarFrontFile) {
    formData.append("aadhaarFront", aadhaarFrontFile);
  }
  if (aadhaarBackFile) {
    formData.append("aadhaarBack", aadhaarBackFile);
  }
  if (panFile) {
    formData.append("panDocument", panFile);
  }

  try {
    const response = await kycClient.post("/api/vendors/kyc", formData, {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    });
    return response.data;
  } catch (error) {
    const cleanMessage = getKycErrorMessage(error, "KYC submission failed.");
    const customError = new Error(cleanMessage, { cause: error });
    customError.response = error.response;
    throw customError;
  }
}


export async function submitVendorGst({
  gstNumber,
  legalName,
  businessType,
  registrationNumber,
  businessAddress,
  gstCertificateFile,
}) {
  const formData = new FormData();
  formData.append("gstNumber", (gstNumber || "").trim().toUpperCase());
  formData.append("legalName", (legalName || "").trim());
  formData.append("businessType", (businessType || "").trim());
  formData.append("registrationNumber", (registrationNumber || "").trim());
  formData.append("businessAddress", (businessAddress || "").trim());

  if (gstCertificateFile) {
    formData.append("gstCertificate", gstCertificateFile);
  }

  try {
    const response = await kycClient.post("/api/vendors/gst", formData, {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    });
    return response.data;
  } catch (error) {
    const cleanMessage = getKycErrorMessage(error, "GST details submission failed.");
    const customError = new Error(cleanMessage, { cause: error });
    customError.response = error.response;
    throw customError;
  }
}


export async function submitVendorBank({
  accountNumber,
  accountHolderName,
  bankName,
  ifscCode,
  branchAddress,
  bankDocumentFile,
}) {
  const formData = new FormData();
  formData.append("accountNumber", (accountNumber || "").toString().trim());
  formData.append("accountHolderName", (accountHolderName || "").trim());
  formData.append("bankName", (bankName || "").trim());
  formData.append("ifscCode", (ifscCode || "").trim().toUpperCase());
  formData.append("branchAddress", (branchAddress || "").trim());

  if (bankDocumentFile) {
    formData.append("bankDocument", bankDocumentFile);
  }

  try {
    const response = await kycClient.post("/api/vendors/bank", formData, {
      headers: {
        "Content-Type": "multipart/form-data",
      },
    });
    return response.data;
  } catch (error) {
    const cleanMessage = getKycErrorMessage(error, "Bank details submission failed.");
    const customError = new Error(cleanMessage, { cause: error });
    customError.response = error.response;
    throw customError;
  }
}


export async function getVendorProfileSummary() {
  try {
    const response = await kycClient.get("/api/vendors/profile/summary");
    return response.data;
  } catch (error) {
    const cleanMessage = getKycErrorMessage(error, "Failed to fetch profile summary.");
    const customError = new Error(cleanMessage, { cause: error });
    customError.response = error.response;
    throw customError;
  }
}
