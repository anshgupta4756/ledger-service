import { LoaderCircle } from "lucide-react";

export default function LoadingButton({ loading, children, ...props }) {
  return (
    <button {...props} disabled={loading || props.disabled}>
      {loading && <LoaderCircle className="spin" size={17} />}
      {loading ? "Please wait…" : children}
    </button>
  );
}
