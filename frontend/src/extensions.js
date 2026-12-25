import { http } from "./api.js";

// Disabled by default. Only configure paths after agreeing the payloads with the server.
// Keep requests on the configured API client, with the signed-in user's identity.
export function optionalActions(env = {}) {
  const post = (path) => {
    if (!path || !/^\/[a-z0-9_-]+(?:\/[a-z0-9_-]+)*$/i.test(path)) return null;
    return (body) => http.post(path, body);
  };
  return {
    editPet: post(env.VITE_EDIT_PET_PATH),
    removePet: post(env.VITE_REMOVE_PET_PATH),
    assign: post(env.VITE_ASSIGN_PATH),
    confirmDifference: post(env.VITE_CONFIRM_DIFFERENCE_PATH),
    servicePhotos: post(env.VITE_SERVICE_PHOTOS_PATH),
    credential: post(env.VITE_CREDENTIAL_VIEW_PATH),
  };
}
export const extra = optionalActions(import.meta.env);
export function serviceFiles(orderId, sitterId, files) {
  const data = new FormData();
  data.append("orderId", String(orderId));
  data.append("sitterId", String(sitterId));
  for (const file of files) data.append("files", file);
  return data;
}
