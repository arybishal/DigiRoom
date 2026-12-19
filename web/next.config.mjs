/** @type {import('next').NextConfig} */
const nextConfig = {
  reactStrictMode: true,
  // Private signed/relative image URLs are served directly from the backend;
  // do not proxy them through a shared image-optimiser cache.
  images: { unoptimized: true },
};
export default nextConfig;
