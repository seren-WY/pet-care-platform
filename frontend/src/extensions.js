import { http } from "./api.js";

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
const env = import.meta.env || {};
export const extra = optionalActions({
  VITE_EDIT_PET_PATH: env.VITE_EDIT_PET_PATH || "/pet/edit",
  VITE_REMOVE_PET_PATH: env.VITE_REMOVE_PET_PATH || "/pet/remove",
  VITE_ASSIGN_PATH: env.VITE_ASSIGN_PATH || "/admin/assign",
  VITE_CONFIRM_DIFFERENCE_PATH:
    env.VITE_CONFIRM_DIFFERENCE_PATH || "/handover/confirm",
  VITE_SERVICE_PHOTOS_PATH:
    env.VITE_SERVICE_PHOTOS_PATH || "/service-record/photos",
  VITE_CREDENTIAL_VIEW_PATH:
    env.VITE_CREDENTIAL_VIEW_PATH || "/credential/view",
});
export function serviceFiles(orderId, sitterId, files) {
  const data = new FormData();
  data.append("orderId", String(orderId));
  data.append("sitterId", String(sitterId));
  for (const file of files) data.append("files", file);
  return data;
}
