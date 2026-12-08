import axiosClient from "./axiosClient";

export const authClient = axiosClient;


export const getErrorMessage = (error, fallback = "An unexpected error occurred.") => {
  if (error.response?.data) {
    const data = error.response.data;
    if (typeof data === "string") return data;
    if (data.message) return data.message;
    if (data.error) return data.error;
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

export const setAuthSession = (authResponse, fallbackEmail = "") => {
  if (!authResponse) return;

  const token = authResponse.accessToken;
  const username = authResponse.username || "";
  const vendorId = authResponse.vendorId || authResponse.id || username || "vendor";
  const email = authResponse.email || fallbackEmail || "";

  if (token) {
    sessionStorage.setItem("cityspaceAccessToken", token);
    localStorage.setItem("cityspaceAccessToken", token);
  }
  if (authResponse.refreshToken) {
    sessionStorage.setItem("cityspaceRefreshToken", authResponse.refreshToken);
    localStorage.setItem("cityspaceRefreshToken", authResponse.refreshToken);
  }

  sessionStorage.setItem("cityspaceVendorAuthenticated", "true");
  sessionStorage.setItem("cityspaceVendorName", username || vendorId);
  sessionStorage.setItem("cityspaceVendorEmail", email);
  sessionStorage.setItem("memberProfileId", vendorId);

  localStorage.setItem("cityspaceVendorAuthenticated", "true");
  localStorage.setItem("cityspaceVendorName", username || vendorId);
  localStorage.setItem("cityspaceVendorEmail", email);
  localStorage.setItem("memberProfileId", vendorId);
};

export const clearAuthSession = () => {
  const keys = [
    "cityspaceAccessToken",
    "cityspaceRefreshToken",
    "cityspaceVendorAuthenticated",
    "cityspaceVendorName",
    "cityspaceVendorEmail",
    "memberProfileId",
    "signupProfile",
  ];
  keys.forEach((key) => {
    sessionStorage.removeItem(key);
    localStorage.removeItem(key);
  });
};



export const loginVendor = async ({ email, username, loginId, password }) => {
  const id = (loginId || email || username || "").trim();
  const payload = {
    loginId: id,
    password,
  };

  try {
    let response;
    try {
      response = await authClient.post("/api/vendor/auth/login", payload);
    } catch (err) {
      if (err.response?.status === 404) {
        response = await authClient.post("/api/auth/login", payload);
      } else {
        throw err;
      }
    }

    const data = response.data;
    if (data.requiresOtp) {
      if (data.verificationId) {
        sessionStorage.setItem("vendorVerificationId", data.verificationId);
        localStorage.setItem("vendorVerificationId", data.verificationId);
      }
      return {
        ...data,
        id: data.vendorId || data.username || id,
        email: data.email || email || (id.includes("@") ? id : ""),
      };
    }

    setAuthSession(data, email || id);
    return {
      ...data,
      id: data.vendorId || data.id || data.username || id,
      email: data.email || (id.includes("@") ? id : ""),
    };
  } catch (error) {
    const message = getErrorMessage(
      error,
      "Unable to log in. Please check your credentials.",
    );
    throw new Error(message, { cause: error });
  }
};

export const verifyLoginOtp = async ({ verificationId, otp, email }) => {
  const vid =
    verificationId ||
    sessionStorage.getItem("vendorVerificationId") ||
    localStorage.getItem("vendorVerificationId") ||
    "";
  try {
    const response = await authClient.post(
      "/api/vendor/auth/verify-login-otp",
      {
        verificationId: vid,
        otp: (otp || "").trim(),
      },
    );
    const data = response.data;
    sessionStorage.removeItem("vendorVerificationId");
    localStorage.removeItem("vendorVerificationId");
    setAuthSession(data, email || data.email || "");
    return {
      ...data,
      id: data.vendorId || data.username || "",
      email: data.email || email || "",
    };
  } catch (error) {
    throw new Error(
      getErrorMessage(error, "Invalid or expired sign-in code."),
      { cause: error },
    );
  }
};

/**
 * Register Vendor (supports /api/vendor/auth/register and fallback /api/auth/register)
 */
export const registerVendor = async ({
  username,
  email,
  password,
  confirmPassword,
  mobileNumber = "",
  countryCode = "",
}) => {
  const cleanUsername = (username || "").trim();
  const cleanEmail = (email || "").trim().toLowerCase();
  const pwd = password || "";
  const confirmPwd = confirmPassword || pwd;

  const payload = {
    username: cleanUsername,
    email: cleanEmail,
    password: pwd,
    confirmPassword: confirmPwd,
  };

  if (mobileNumber && mobileNumber.trim()) {
    payload.mobileNumber = mobileNumber.trim();
  }
  if (countryCode && countryCode.trim()) {
    payload.countryCode = countryCode.trim();
  }

  try {
    let response;
    try {
      response = await authClient.post("/api/vendor/auth/register", payload);
    } catch (err) {
      if (err.response?.status === 404) {
        response = await authClient.post("/api/auth/register", payload);
      } else {
        throw err;
      }
    }

    const data = response.data;
    const vendorId = data.vendorId || data.id || cleanUsername;

    const result = {
      ...data,
      id: vendorId,
      username: data.username || cleanUsername,
      email: data.email || cleanEmail,
      verificationId: data.verificationId,
    };

    if (data.verificationId) {
      sessionStorage.setItem("vendorVerificationId", data.verificationId);
      localStorage.setItem("vendorVerificationId", data.verificationId);
    }

    setAuthSession(
      {
        ...result,
        vendorId,
        username: result.username,
      },
      cleanEmail,
    );

    return result;
  } catch (error) {
    const message = getErrorMessage(
      error,
      "Unable to create vendor account. Please try again.",
    );
    throw new Error(message, { cause: error });
  }
};

export const verifyOtp = async ({ verificationId, otp }) => {
  const vid =
    verificationId ||
    sessionStorage.getItem("vendorVerificationId") ||
    localStorage.getItem("vendorVerificationId") ||
    "";
  try {
    const response = await authClient.post("/api/vendor/auth/verify-otp", {
      verificationId: vid,
      otp: (otp || "").trim(),
    });
    return response.data;
  } catch (error) {
    throw new Error(getErrorMessage(error, "Invalid or expired OTP."), { cause: error });
  }
};

export const resendOtp = async ({ verificationId }) => {
  const vid =
    verificationId ||
    sessionStorage.getItem("vendorVerificationId") ||
    localStorage.getItem("vendorVerificationId") ||
    "";
  try {
    const response = await authClient.post("/api/vendor/auth/resend-otp", {
      verificationId: vid,
    });
    return response.data;
  } catch (error) {
    throw new Error(getErrorMessage(error, "Failed to resend OTP."), { cause: error });
  }
};

export const loginWithGoogle = async (idToken) => {
  try {
    const response = await authClient.post("/api/vendor/auth/google-login", {
      idToken,
    });
    const data = response.data;
    setAuthSession(data);
    return data;
  } catch (error) {
    throw new Error(getErrorMessage(error, "Google sign in failed."), { cause: error });
  }
};

export const fetchVendorProfile = async (vendorId) => {
  try {
    const response = await authClient.get(
      `/api/vendor/auth/profile/${encodeURIComponent(vendorId)}`,
    );
    return response.data;
  } catch (error) {
    throw new Error(getErrorMessage(error, "Failed to fetch vendor profile."), {
      cause: error,
    });
  }
};

export const forgotPassword = async (email) => {
  const cleanEmail = (email || "").trim().toLowerCase();
  try {
    const response = await authClient.post(
      `/api/vendor/auth/forgot-password?email=${encodeURIComponent(cleanEmail)}`,
      { email: cleanEmail },
    );
    return response.data;
  } catch (error) {
    const message = getErrorMessage(
      error,
      "Unable to send password reset OTP. Please try again."
    );
    throw new Error(message, { cause: error });
  }
};

export const resetPassword = async ({ resetToken, otp, email, newPassword, confirmPassword }) => {
  const code = (resetToken || otp || "").trim();
  const cleanEmail = (email || "").trim().toLowerCase();
  try {
    const response = await authClient.post("/api/vendor/auth/reset-password", {
      resetToken: code,
      otp: code,
      email: cleanEmail,
      newPassword,
      confirmPassword,
    });
    return response.data;
  } catch (error) {
    const message = getErrorMessage(
      error,
      "Failed to reset password. Please check your OTP and try again."
    );
    throw new Error(message, { cause: error });
  }
};

export const authenticateUser = loginVendor;
export const registerUser = registerVendor;

export default {
  loginVendor,
  registerVendor,
  verifyOtp,
  verifyLoginOtp,
  resendOtp,
  loginWithGoogle,
  fetchVendorProfile,
  forgotPassword,
  resetPassword,
  authenticateUser,
  registerUser,
  setAuthSession,
  clearAuthSession,
  getErrorMessage,
};
