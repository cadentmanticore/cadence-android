import Gestures from "@/components/Gestures";
import catalog from "@/data/catalog.json";

export default function Page() {
  const surfaces = catalog.filter((e) => e.id.startsWith("gesture.surface.")).map((e) => e.name.replace("Gesture surface: ", ""));
  const kinds = catalog.filter((e) => e.id.startsWith("gesture.kind.")).map((e) => e.name.replace("Gesture: ", ""));
  const actions = catalog.filter((e) => e.id.startsWith("action.")).map((e) => e.name);
  return <Gestures surfaces={surfaces} kinds={kinds} actions={actions} />;
}
